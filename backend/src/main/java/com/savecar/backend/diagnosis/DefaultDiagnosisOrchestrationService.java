package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardPushService;
import com.savecar.backend.websocket.DiagnosisMessageContext;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

/**
 * Track B automatic diagnosis, legacy simulator payload, and manual diagnosis requests
 * are all orchestrated here and converted into the dashboard websocket contract.
 *
 * <p>Manual diagnosis is intentionally delayed for a fixed collection window so that the
 * frontend can stay in "collecting" state instead of immediately completing.</p>
 */
@Service
public class DefaultDiagnosisOrchestrationService implements DiagnosisOrchestrationService {

    private final DiagnosisClient diagnosisClient;
    private final GptEnrichmentService gptEnrichmentService;
    private final DashboardPushService dashboardPushService;
    private final SimulatorSnapshotMapper simulatorSnapshotMapper;
    private final DashboardDiagnosisMapper dashboardDiagnosisMapper;
    private final DashboardCompatibilityMapper dashboardCompatibilityMapper;
    private final SimulatorClient simulatorClient;
    private final DiagnosisHistoryService diagnosisHistoryService;
    private final TaskScheduler taskScheduler;
    private final long manualWindowSeconds;

    public DefaultDiagnosisOrchestrationService(
            DiagnosisClient diagnosisClient,
            GptEnrichmentService gptEnrichmentService,
            DashboardPushService dashboardPushService,
            SimulatorSnapshotMapper simulatorSnapshotMapper,
            DashboardDiagnosisMapper dashboardDiagnosisMapper,
            DashboardCompatibilityMapper dashboardCompatibilityMapper,
            SimulatorClient simulatorClient,
            DiagnosisHistoryService diagnosisHistoryService,
            TaskScheduler taskScheduler,
            @Value("${savecar.diagnosis.manual-window-seconds:10}") long manualWindowSeconds
    ) {
        this.diagnosisClient = diagnosisClient;
        this.gptEnrichmentService = gptEnrichmentService;
        this.dashboardPushService = dashboardPushService;
        this.simulatorSnapshotMapper = simulatorSnapshotMapper;
        this.dashboardDiagnosisMapper = dashboardDiagnosisMapper;
        this.dashboardCompatibilityMapper = dashboardCompatibilityMapper;
        this.simulatorClient = simulatorClient;
        this.diagnosisHistoryService = diagnosisHistoryService;
        this.taskScheduler = taskScheduler;
        this.manualWindowSeconds = manualWindowSeconds;
    }

    /**
     * Primary automatic diagnosis path for the simulator snapshot payload.
     */
    @Override
    public void handleSimulatorSnapshot(SimulatorSnapshotRequest request) {
        AiDiagnosisRequest aiDiagnosisRequest = simulatorSnapshotMapper.toAiDiagnosisRequest(request);
        DiagnosisResult diagnosisResult = diagnosisClient.requestDiagnosis(aiDiagnosisRequest);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(diagnosisResult, aiDiagnosisRequest);
        LightTelemetryMessage telemetry = toTelemetry(request);

        publishDiagnosis(telemetry, diagnosisResult, watchGuidance, DiagnosisTriggerType.AUTO, null);
    }

    /**
     * Current local simulator still sends the averaged legacy Track B payload every 10 seconds.
     * The backend keeps accepting that payload as the automatic diagnosis contract.
     */
    @Override
    public void handleLegacyTrackBRequest(LegacyTrackBRequest request) {
        DiagnosisResult diagnosisResult = buildLegacyFallbackDiagnosis(request);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(
                diagnosisResult,
                toLegacyAiDiagnosisRequest(request)
        );
        String gear = simulatorClient.getDrivingState()
                .map(com.savecar.backend.simulator.dto.SimulatorDrivingState::gear)
                .orElse("D");
        LightTelemetryMessage telemetry = new LightTelemetryMessage(
                request.vehicleId(),
                request.nodeSignals().speedObd().intValue(),
                request.nodeSignals().speedObd().intValue(),
                request.nodeSignals().engineRpm().intValue(),
                gear,
                request.windowEnd().toInstant()
        );

        publishDiagnosis(telemetry, diagnosisResult, watchGuidance, DiagnosisTriggerType.AUTO, null);
    }

    /**
     * Manual diagnosis starts immediately from the API point of view, but the actual diagnosis
     * result is published after the configured manual collection window.
     *
     * <p>This preserves the dashboard's delayed/collecting UX and lets the frontend suppress
     * automatic results while the user-initiated diagnosis is in progress.</p>
     */
    @Override
    public String handleManualDiagnosisRequest(ManualDiagnosisRequest request) {
        String jobId = UUID.randomUUID().toString();
        taskScheduler.schedule(
                () -> runManualDiagnosisJob(request, jobId),
                Instant.now().plusSeconds(manualWindowSeconds)
        );
        return jobId;
    }

    /**
     * Executes the actual manual diagnosis after the collection window elapses.
     *
     * <p>For now the backend does not pull a dedicated raw 10-second buffer from the simulator.
     * Instead it evaluates the latest simulator control/driving state after the delay and
     * publishes that result as the manual diagnosis output.</p>
     */
    private void runManualDiagnosisJob(ManualDiagnosisRequest request, String jobId) {
        var latestControl = simulatorClient.getLatestControl()
                .orElseThrow(() -> new IllegalStateException("Simulator latest control is unavailable."));
        var drivingState = simulatorClient.getDrivingState()
                .orElseThrow(() -> new IllegalStateException("Simulator driving state is unavailable."));
        boolean watch = latestControl.scenarioActive() && !"NORMAL".equalsIgnoreCase(latestControl.scenarioId());

        DiagnosisResult diagnosisResult = new DiagnosisResult(
                request.vehicleId(),
                Instant.now(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                watch ? 0.74 : 0.04,
                watch ? 0.24 : 0.0,
                watch ? List.of(new CauseCandidate(
                        latestControl.scenarioId().toLowerCase(Locale.ROOT).replace('_', '-'),
                        latestControl.scenarioLabel(),
                        0.78
                )) : List.of(),
                watch ? 0.78 : 0.97,
                List.of()
        );

        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(
                diagnosisResult,
                new AiDiagnosisRequest(
                        request.vehicleId(),
                        OffsetDateTime.now(),
                        "SIMULATOR_MANUAL_REQUEST",
                        latestControl.scenarioId(),
                        latestControl.scenarioActive(),
                        (int) manualWindowSeconds,
                        1,
                        List.of()
                )
        );

        LightTelemetryMessage telemetry = new LightTelemetryMessage(
                request.vehicleId(),
                drivingState.speed(),
                drivingState.speed(),
                drivingState.rpm(),
                drivingState.gear(),
                Instant.now()
        );

        publishDiagnosis(telemetry, diagnosisResult, watchGuidance, DiagnosisTriggerType.MANUAL, jobId);
    }

    /**
     * Expands the internal diagnosis result into dashboard payload, stores history, and pushes it
     * through websocket topics used by the current frontend.
     */
    private DashboardDiagnosisMessage publishDiagnosis(
            LightTelemetryMessage telemetry,
            DiagnosisResult diagnosisResult,
            Optional<WatchGuidance> watchGuidance,
            DiagnosisTriggerType triggerType,
            String jobId
    ) {
        boolean reviewed = diagnosisResult.status() == VehicleStatus.NORMAL;
        DiagnosisMessageContext context = new DiagnosisMessageContext(
                UUID.randomUUID().toString(),
                diagnosisResult.timestamp(),
                reviewed,
                triggerType,
                jobId
        );
        DashboardDiagnosisMessage diagnosisMessage = dashboardDiagnosisMapper.toDashboardDiagnosisMessage(
                diagnosisResult,
                watchGuidance,
                context
        );
        diagnosisHistoryService.save(diagnosisMessage);

        dashboardPushService.pushLightTelemetry(telemetry);
        dashboardPushService.pushDiagnosis(diagnosisMessage);
        dashboardPushService.pushDashboardCompatibility(
                dashboardCompatibilityMapper.toCompatibilityMessage(telemetry, diagnosisResult, watchGuidance)
        );
        return diagnosisMessage;
    }

    /**
     * Adapts the legacy automatic payload into the minimal AI request shape used by GPT enrichment.
     */
    private AiDiagnosisRequest toLegacyAiDiagnosisRequest(LegacyTrackBRequest request) {
        return new AiDiagnosisRequest(
                request.vehicleId(),
                request.windowEnd(),
                "SIMULATOR_LEGACY_WINDOW",
                request.scenarioTag(),
                !"NORMAL".equalsIgnoreCase(request.scenarioTag()),
                10,
                1,
                List.of()
        );
    }

    /**
     * Stub fallback diagnosis for the current averaged legacy Track B payload.
     */
    private DiagnosisResult buildLegacyFallbackDiagnosis(LegacyTrackBRequest request) {
        boolean watch = !"NORMAL".equalsIgnoreCase(request.scenarioTag());

        return new DiagnosisResult(
                request.vehicleId(),
                request.windowEnd().toInstant(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                watch ? 0.74 : 0.04,
                watch ? 0.24 : 0.0,
                watch ? List.of(new CauseCandidate(
                        request.scenarioTag().toLowerCase(Locale.ROOT).replace('_', '-'),
                        request.scenarioTag(),
                        0.78
                )) : List.of(),
                watch ? 0.78 : 0.97,
                List.of(
                        new EvidenceItem("egrError", request.ecuSignals().egrError(), 2.0, request.ecuSignals().egrError() - 2.0),
                        new EvidenceItem(
                                "dpfBank1DeltaPressure",
                                request.ecuSignals().dpfBank1DeltaPressure(),
                                1.2,
                                request.ecuSignals().dpfBank1DeltaPressure() - 1.2
                        ),
                        new EvidenceItem(
                                "exhaustPressureBank1",
                                request.ecuSignals().exhaustPressureBank1(),
                                1.5,
                                request.ecuSignals().exhaustPressureBank1() - 1.5
                        )
                )
        );
    }

    /**
     * Converts the newest simulator sample into the Track A websocket telemetry shape.
     */
    private LightTelemetryMessage toTelemetry(SimulatorSnapshotRequest request) {
        SimulatorSnapshotSample sample = request.samples().get(request.samples().size() - 1);
        return new LightTelemetryMessage(
                request.vehicleId(),
                sample.driving().speed(),
                sample.driving().speed(),
                sample.driving().rpm(),
                sample.driving().gear(),
                request.timestamp().toInstant()
        );
    }
}
