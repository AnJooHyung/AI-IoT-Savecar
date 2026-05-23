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
 * Track B 자동 진단, legacy simulator payload 처리, 수동 진단 요청을 하나로 묶는 조정 서비스다.
 *
 * <p>수동 진단은 더 이상 현재 상태만 보고 즉석 생성하지 않는다. 항상 실제 주행 10초 window를
 * 사용하며, D/N/R에서는 요청 이후 완성되는 최신 window를, P에서는 직전에 완성된 마지막 유효
 * 주행 window를 재사용한다.</p>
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
     * 현재 simulator가 10초마다 보내는 legacy averaged Track B payload 처리 경로다.
     */
    @Override
    public void handleLegacyTrackBRequest(LegacyTrackBRequest request) {
        DiagnosisResult diagnosisResult = buildLegacyWindowDiagnosis(request);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(
                diagnosisResult,
                toLegacyAiDiagnosisRequest(request)
        );
        String gear = simulatorClient.getDrivingState()
                .map(SimulatorDrivingState::gear)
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
     * 수동 진단은 jobId를 즉시 발급하되, 실제 결과는 주행 10초 window가 준비된 뒤 publish한다.
     */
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

    /**
     * D/N/R에서는 요청 이후 완성된 최신 window를, P에서는 시작 시점에 고정한 마지막 유효 window를 사용한다.
     */
    // In P, reuse the last actual driving window even if the current UI-selected
    // fault scenario changed after parking. The manual diagnosis must describe the
    // last real 10-second driving data instead of rejecting on scenario mismatch.
    private ManualDiagnosisJobContext buildManualDiagnosisJobContext(
            ManualDiagnosisRequest request,
            SimulatorLatestControl latestControl,
            String jobId,
            Instant requestedAt
    ) {
        if ("P".equals(latestControl.gear())) {
            LegacyTrackBRequest pinnedWindow = simulatorClient.getLatestDiagnosisWindow()
                    .flatMap(window -> validatePinnedWindow(window, request.vehicleId(), requestedAt))
                    .orElseThrow(() -> new ManualDiagnosisStartRejectedException(MANUAL_DIAGNOSIS_REJECTED_MESSAGE));

            return new ManualDiagnosisJobContext(
                    jobId,
                    request.vehicleId(),
                    requestedAt,
                    latestControl.gear(),
                    latestControl.faultScenarioId(),
                    ManualWindowMode.PINNED_LAST_WINDOW,
                    pinnedWindow
            );
        }

        return new ManualDiagnosisJobContext(
                jobId,
                request.vehicleId(),
                requestedAt,
                latestControl.gear(),
                latestControl.faultScenarioId(),
                ManualWindowMode.LIVE_WINDOW,
                null
        );
    }

    /**
     * 수집 지연 이후 실제 수동 진단을 수행한다. LIVE mode는 요청 이후 새로 완성된 window가 필요하고,
     * PINNED mode는 시작 시점에 고정한 마지막 유효 주행 window를 재사용한다.
     */
    private void runManualDiagnosisJob(ManualDiagnosisJobContext context) {
        LegacyTrackBRequest diagnosisWindow = switch (context.mode()) {
            case PINNED_LAST_WINDOW -> context.pinnedWindow();
            case LIVE_WINDOW -> resolveLiveDiagnosisWindow(context).orElse(null);
        };

        if (diagnosisWindow == null) {
            return;
        }

        DiagnosisResult diagnosisResult = buildLegacyWindowDiagnosis(diagnosisWindow);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(
                diagnosisResult,
                toLegacyAiDiagnosisRequest(diagnosisWindow)
        );
        LightTelemetryMessage telemetry = buildManualTelemetry(diagnosisWindow, context.requestedGear());

        publishDiagnosis(telemetry, diagnosisResult, watchGuidance, DiagnosisTriggerType.MANUAL, context.jobId());
    }

    /**
     * In P gear we reuse the last real driving window itself.
     *
     * <p>We only require the same vehicle and a fresh enough window. The current
     * fault scenario selected after parking may differ from the last collected
     * driving window, but the manual diagnosis should still explain that last
     * actual 10-second driving data instead of rejecting the request.</p>
     */
    private Optional<LegacyTrackBRequest> validatePinnedWindow(
            SimulatorDiagnosisWindow latestDiagnosisWindow,
            String vehicleId,
            Instant requestedAt
    ) {
        if (!latestDiagnosisWindow.available() || latestDiagnosisWindow.window() == null || latestDiagnosisWindow.capturedAt() == null) {
            return Optional.empty();
        }

        LegacyTrackBRequest window = latestDiagnosisWindow.window();
        if (!vehicleId.equals(window.vehicleId())) {
            return Optional.empty();
        }
        if (window.windowEnd().toInstant().isBefore(requestedAt.minusSeconds(manualPinnedWindowMaxAgeSeconds))) {
            return Optional.empty();
        }

        return Optional.of(window);
    }

    private Optional<LegacyTrackBRequest> resolveLiveDiagnosisWindow(ManualDiagnosisJobContext context) {
        return simulatorClient.getLatestDiagnosisWindow()
                .map(SimulatorDiagnosisWindow::window)
                .filter(window -> window != null)
                .filter(window -> context.vehicleId().equals(window.vehicleId()))
                .filter(window -> context.requestedFaultScenarioId().equalsIgnoreCase(window.scenarioTag()))
                .filter(window -> !window.windowEnd().toInstant().isBefore(context.requestedAt()));
    }

    /**
     * 수동 진단도 자동 진단과 같은 legacy 10초 window를 기준으로 diagnosis를 생성한다.
     */
    private DiagnosisResult buildLegacyWindowDiagnosis(LegacyTrackBRequest request) {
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

    private LightTelemetryMessage buildManualTelemetry(LegacyTrackBRequest window, String requestedGear) {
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

        return new LightTelemetryMessage(
                window.vehicleId(),
                window.nodeSignals().speedObd().intValue(),
                window.nodeSignals().speedObd().intValue(),
                window.nodeSignals().engineRpm().intValue(),
                requestedGear,
                window.windowEnd().toInstant()
        );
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
     * legacy payload를 GPT enrichment용 최소 AI request 형태로 변환한다.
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

    private enum ManualWindowMode {
        LIVE_WINDOW,
        PINNED_LAST_WINDOW
    }

    private record ManualDiagnosisJobContext(
            String jobId,
            String vehicleId,
            Instant requestedAt,
            String requestedGear,
            String requestedFaultScenarioId,
            ManualWindowMode mode,
            LegacyTrackBRequest pinnedWindow
    ) {
    }
}
