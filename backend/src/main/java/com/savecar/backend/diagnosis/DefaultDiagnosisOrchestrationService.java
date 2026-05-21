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
 * Track B 자동 진단, legacy simulator payload 처리, 수동 진단 요청을 한곳에서 조율한다.
 *
 * <p>최종 책임은 세 가지다.</p>
 *
 * <ul>
 *     <li>진단 결과를 만든다.</li>
 *     <li>dashboard가 기대하는 websocket payload로 변환한다.</li>
 *     <li>진단 이력 저장과 websocket push를 함께 수행한다.</li>
 * </ul>
 *
 * <p>수동 진단은 frontend가 collecting 상태를 유지할 수 있도록 즉시 완료하지 않고
 * 일정 시간 지연 후 결과를 publish한다.</p>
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
     * newer snapshot payload를 사용하는 자동 진단 경로다.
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
     * 현재 로컬 simulator가 10초마다 보내는 legacy averaged Track B payload 처리 경로다.
     *
     * <p>실제 현장 코드가 완전히 정리되기 전까지는 이 경로를 자동 진단의 주 계약으로 유지한다.</p>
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
     * 수동 진단은 API 응답 자체는 즉시 끝나지만, 실제 진단 결과 publish는 지연 후 수행한다.
     *
     * <p>이렇게 해야 dashboard가 collecting / 지연 상태를 유지하면서
     * 자동 진단 결과보다 사용자의 수동 요청 흐름을 우선 따라갈 수 있다.</p>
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
     * 수집 지연 시간이 끝난 뒤 실제 수동 진단을 수행한다.
     *
     * <p>현재는 simulator의 별도 raw 10초 buffer를 다시 끌어오지 않고,
     * 지연이 끝난 시점의 latest control / driving state를 기준으로 결과를 만든다.</p>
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
     * 내부 진단 결과를 dashboard 계약으로 확장하고, 이력 저장과 websocket push를 함께 수행한다.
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
        diagnosisHistoryService.save(diagnosisResult.vehicleId(), diagnosisMessage);

        dashboardPushService.pushLightTelemetry(telemetry);
        dashboardPushService.pushDiagnosis(diagnosisMessage);
        dashboardPushService.pushDashboardCompatibility(
                dashboardCompatibilityMapper.toCompatibilityMessage(telemetry, diagnosisResult, watchGuidance)
        );
        return diagnosisMessage;
    }

    /**
     * legacy 자동 진단 payload를 GPT enrichment에 필요한 최소 AI request 형태로 바꾼다.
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
     * 현재 legacy Track B payload를 기준으로 만드는 stub 진단 결과다.
     *
     * <p>`scenarioTag=NORMAL`이면 NORMAL, 그 외면 WATCH만 반환한다.</p>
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
     * 최신 simulator sample을 Track A websocket telemetry 형태로 바꾼다.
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
