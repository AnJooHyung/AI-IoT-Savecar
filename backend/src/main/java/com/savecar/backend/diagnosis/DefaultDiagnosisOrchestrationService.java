package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.EcuWindowRequest;
import com.savecar.backend.simulator.dto.EcuWindowSample;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorDiagnosisWindow;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardPushService;
import com.savecar.backend.websocket.DiagnosisMessageContext;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.AiAirIntakeEcu;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiDrivingState;
import com.savecar.backend.diagnosis.dto.AiEngineEcu;
import com.savecar.backend.diagnosis.dto.AiExhaustEcu;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

/**
 * Coordinates simulator Track B ingestion, AI diagnosis invocation, WATCH-only GPT enrichment,
 * and dashboard publishing. Track B diagnosis always flows through the active {@link DiagnosisClient}.
 */
@Service
public class DefaultDiagnosisOrchestrationService implements DiagnosisOrchestrationService {

    private static final String MANUAL_DIAGNOSIS_REJECTED_MESSAGE = "최근 유효한 주행 10초 데이터가 없어 수동 진단을 시작할 수 없습니다.";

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
    private final long manualPinnedWindowMaxAgeSeconds;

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
            @Value("${savecar.diagnosis.manual-window-seconds:10}") long manualWindowSeconds,
            @Value("${savecar.diagnosis.manual-pinned-window-max-age-seconds:30}") long manualPinnedWindowMaxAgeSeconds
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
        this.manualPinnedWindowMaxAgeSeconds = manualPinnedWindowMaxAgeSeconds;
    }

    @Override
    public void handleSimulatorSnapshot(SimulatorSnapshotRequest request) {
        AiDiagnosisRequest aiDiagnosisRequest = simulatorSnapshotMapper.toAiDiagnosisRequest(request);
        DiagnosisResult diagnosisResult = diagnosisClient.requestDiagnosis(aiDiagnosisRequest);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(diagnosisResult, aiDiagnosisRequest);
        LightTelemetryMessage telemetry = toTelemetry(request);
        publishDiagnosis(telemetry, diagnosisResult, watchGuidance, DiagnosisTriggerType.AUTO, null);
    }

    @Override
    public void handleEcuWindowRequest(EcuWindowRequest request) {
        AiDiagnosisRequest aiDiagnosisRequest = toAiDiagnosisRequest(request);
        DiagnosisResult diagnosisResult = diagnosisClient.requestDiagnosis(aiDiagnosisRequest);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(diagnosisResult, aiDiagnosisRequest);
        LightTelemetryMessage telemetry = buildWindowTelemetry(request);
        publishDiagnosis(telemetry, diagnosisResult, watchGuidance, DiagnosisTriggerType.AUTO, null);
    }

    @Override
    public String handleManualDiagnosisRequest(ManualDiagnosisRequest request) {
        SimulatorLatestControl latestControl = simulatorClient.getLatestControl()
                .orElseThrow(() -> new ManualDiagnosisStartRejectedException(MANUAL_DIAGNOSIS_REJECTED_MESSAGE));

        Instant requestedAt = Instant.now();
        String jobId = UUID.randomUUID().toString();
        ManualDiagnosisJobContext context = buildManualDiagnosisJobContext(request, latestControl, jobId, requestedAt);

        taskScheduler.schedule(
                () -> runManualDiagnosisJob(context),
                requestedAt.plusSeconds(manualWindowSeconds)
        );
        return jobId;
    }

    private ManualDiagnosisJobContext buildManualDiagnosisJobContext(
            ManualDiagnosisRequest request,
            SimulatorLatestControl latestControl,
            String jobId,
            Instant requestedAt
    ) {
        if ("P".equals(latestControl.gear())) {
            EcuWindowRequest pinnedWindow = simulatorClient.getLatestDiagnosisWindow()
                    .flatMap(window -> validatePinnedWindow(window, request.vehicleId(), requestedAt))
                    .orElseThrow(() -> new ManualDiagnosisStartRejectedException(MANUAL_DIAGNOSIS_REJECTED_MESSAGE));

            return new ManualDiagnosisJobContext(
                    jobId,
                    request.vehicleId(),
                    requestedAt,
                    latestControl.gear(),
                    ManualWindowMode.PINNED_LAST_WINDOW,
                    pinnedWindow
            );
        }

        return new ManualDiagnosisJobContext(
                jobId,
                request.vehicleId(),
                requestedAt,
                latestControl.gear(),
                ManualWindowMode.LIVE_WINDOW,
                null
        );
    }

    private void runManualDiagnosisJob(ManualDiagnosisJobContext context) {
        EcuWindowRequest diagnosisWindow = switch (context.mode()) {
            case PINNED_LAST_WINDOW -> context.pinnedWindow();
            case LIVE_WINDOW -> resolveLiveDiagnosisWindow(context).orElse(null);
        };

        if (diagnosisWindow == null) {
            return;
        }

        AiDiagnosisRequest aiDiagnosisRequest = toAiDiagnosisRequest(diagnosisWindow);
        DiagnosisResult diagnosisResult = diagnosisClient.requestDiagnosis(aiDiagnosisRequest);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(diagnosisResult, aiDiagnosisRequest);
        LightTelemetryMessage telemetry = buildManualTelemetry(diagnosisWindow, context.requestedGear());
        publishDiagnosis(telemetry, diagnosisResult, watchGuidance, DiagnosisTriggerType.MANUAL, context.jobId());
    }

    private Optional<EcuWindowRequest> validatePinnedWindow(
            SimulatorDiagnosisWindow latestDiagnosisWindow,
            String vehicleId,
            Instant requestedAt
    ) {
        if (!latestDiagnosisWindow.available() || latestDiagnosisWindow.window() == null || latestDiagnosisWindow.capturedAt() == null) {
            return Optional.empty();
        }

        EcuWindowRequest window = latestDiagnosisWindow.window();
        if (!vehicleId.equals(window.vehicleId())) {
            return Optional.empty();
        }
        if (window.windowEnd().toInstant().isBefore(requestedAt.minusSeconds(manualPinnedWindowMaxAgeSeconds))) {
            return Optional.empty();
        }

        return Optional.of(window);
    }

    private Optional<EcuWindowRequest> resolveLiveDiagnosisWindow(ManualDiagnosisJobContext context) {
        return simulatorClient.getLatestDiagnosisWindow()
                .map(SimulatorDiagnosisWindow::window)
                .filter(window -> window != null)
                .filter(window -> context.vehicleId().equals(window.vehicleId()))
                .filter(window -> !window.windowEnd().toInstant().isBefore(context.requestedAt()));
    }

    private LightTelemetryMessage buildWindowTelemetry(EcuWindowRequest request) {
        EcuWindowSample latestSample = request.samples().get(request.samples().size() - 1);
        return new LightTelemetryMessage(
                request.vehicleId(),
                latestSample.rawSignals().speedObd().intValue(),
                latestSample.rawSignals().speedObd().intValue(),
                latestSample.rawSignals().engineRpm().intValue(),
                latestSample.control().gear(),
                request.windowEnd().toInstant()
        );
    }

    private LightTelemetryMessage buildManualTelemetry(EcuWindowRequest window, String requestedGear) {
        Optional<SimulatorDrivingState> drivingState = simulatorClient.getDrivingState();
        if (drivingState.isPresent()) {
            SimulatorDrivingState current = drivingState.get();
            return new LightTelemetryMessage(
                    window.vehicleId(),
                    current.speed(),
                    current.speed(),
                    current.rpm(),
                    current.gear(),
                    Instant.now()
            );
        }

        EcuWindowSample latestSample = window.samples().get(window.samples().size() - 1);
        return new LightTelemetryMessage(
                window.vehicleId(),
                latestSample.rawSignals().speedObd().intValue(),
                latestSample.rawSignals().speedObd().intValue(),
                latestSample.rawSignals().engineRpm().intValue(),
                requestedGear,
                window.windowEnd().toInstant()
        );
    }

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
        diagnosisHistoryService.save(diagnosisResult.vehicleId(), diagnosisMessage);

        dashboardPushService.pushLightTelemetry(telemetry);
        dashboardPushService.pushDiagnosis(diagnosisMessage);
        dashboardPushService.pushDashboardCompatibility(
                dashboardCompatibilityMapper.toCompatibilityMessage(telemetry, diagnosisResult, watchGuidance)
        );
        return diagnosisMessage;
    }

    private AiDiagnosisRequest toAiDiagnosisRequest(EcuWindowRequest request) {
        ArrayList<AiDiagnosisSample> samples = new ArrayList<>(request.samples().size());
        for (int i = 0; i < request.samples().size(); i++) {
            samples.add(toAiDiagnosisSample(request.samples().get(i), i));
        }
        return new AiDiagnosisRequest(
                request.vehicleId(),
                request.windowEnd(),
                "SIMULATOR_ECU_WINDOW",
                request.faultScenarioId(),
                !"NORMAL".equalsIgnoreCase(request.faultScenarioId()),
                request.samples().size(),
                request.sampleIntervalSec(),
                samples
        );
    }

    private AiDiagnosisSample toAiDiagnosisSample(EcuWindowSample sample, int offsetSec) {
        return new AiDiagnosisSample(
                offsetSec,
                new AiDrivingState(
                        null,
                        sample.rawSignals().speedObd().intValue(),
                        sample.rawSignals().engineRpm().intValue(),
                        sample.control().gear()
                ),
                new AiEngineEcu(
                        sample.rawSignals().engineLoad(),
                        sample.rawSignals().engineCoolantTemperature(),
                        sample.rawSignals().fuelFlowRatePerHour()
                ),
                new AiAirIntakeEcu(
                        sample.derivedSignals().massAirFlowRate(),
                        sample.rawSignals().intakeAirTemperature(),
                        sample.rawSignals().intakeManifoldPressure()
                ),
                new AiExhaustEcu(
                        sample.derivedSignals().egrCommanded(),
                        sample.derivedSignals().egrError(),
                        sample.derivedSignals().exhaustPressureBank1(),
                        sample.derivedSignals().dpfBank1DeltaPressure(),
                        sample.derivedSignals().dpfBank1InletTemperature()
                ),
                sample.aiFeatures() == null ? Map.of() : sample.aiFeatures()
        );
    }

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

    private enum ManualWindowMode {
        LIVE_WINDOW,
        PINNED_LAST_WINDOW
    }

    private record ManualDiagnosisJobContext(
            String jobId,
            String vehicleId,
            Instant requestedAt,
            String requestedGear,
            ManualWindowMode mode,
            EcuWindowRequest pinnedWindow
    ) {
    }
}
