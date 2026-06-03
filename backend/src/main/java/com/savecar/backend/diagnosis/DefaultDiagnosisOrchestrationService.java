package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.gpt.GptDiagnosisService;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisFeatureCatalog;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisScoreCalculator;
import com.savecar.backend.diagnosis.detail.DiagnosisContext;
import com.savecar.backend.diagnosis.detail.DiagnosisContextService;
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
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiDrivingState;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.dto.GptRankedCause;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

/**
 * Coordinates simulator Track B ingestion, AI diagnosis invocation,
 * and dashboard publishing. Track B diagnosis always flows through the active {@link DiagnosisClient}.
 */
@Service
public class DefaultDiagnosisOrchestrationService implements DiagnosisOrchestrationService {

    private static final String MANUAL_DIAGNOSIS_REJECTED_MESSAGE = "최근 유효한 주행 10초 데이터가 없어 수동 진단을 시작할 수 없습니다.";

    private final DiagnosisClient diagnosisClient;
    private final DashboardPushService dashboardPushService;
    private final SimulatorSnapshotMapper simulatorSnapshotMapper;
    private final DashboardDiagnosisMapper dashboardDiagnosisMapper;
    private final DashboardCompatibilityMapper dashboardCompatibilityMapper;
    private final SimulatorClient simulatorClient;
    private final DiagnosisHistoryService diagnosisHistoryService;
    private final DiagnosisContextService diagnosisContextService;
    private final DetailedDiagnosisScoreCalculator detailedDiagnosisScoreCalculator;
    private final GptDiagnosisService gptDiagnosisService;
    private final TaskScheduler taskScheduler;
    private final Executor autoDiagnosisExecutor;
    private final long manualWindowSeconds;
    private final long manualPinnedWindowMaxAgeSeconds;

    public DefaultDiagnosisOrchestrationService(
            DiagnosisClient diagnosisClient,
            DashboardPushService dashboardPushService,
            SimulatorSnapshotMapper simulatorSnapshotMapper,
            DashboardDiagnosisMapper dashboardDiagnosisMapper,
            DashboardCompatibilityMapper dashboardCompatibilityMapper,
            SimulatorClient simulatorClient,
            DiagnosisHistoryService diagnosisHistoryService,
            DiagnosisContextService diagnosisContextService,
            DetailedDiagnosisScoreCalculator detailedDiagnosisScoreCalculator,
            GptDiagnosisService gptDiagnosisService,
            TaskScheduler taskScheduler,
            @Qualifier("autoDiagnosisExecutor") Executor autoDiagnosisExecutor,
            @Value("${savecar.diagnosis.manual-window-seconds:10}") long manualWindowSeconds,
            @Value("${savecar.diagnosis.manual-pinned-window-max-age-seconds:30}") long manualPinnedWindowMaxAgeSeconds
    ) {
        this.diagnosisClient = diagnosisClient;
        this.dashboardPushService = dashboardPushService;
        this.simulatorSnapshotMapper = simulatorSnapshotMapper;
        this.dashboardDiagnosisMapper = dashboardDiagnosisMapper;
        this.dashboardCompatibilityMapper = dashboardCompatibilityMapper;
        this.simulatorClient = simulatorClient;
        this.diagnosisHistoryService = diagnosisHistoryService;
        this.diagnosisContextService = diagnosisContextService;
        this.detailedDiagnosisScoreCalculator = detailedDiagnosisScoreCalculator;
        this.gptDiagnosisService = gptDiagnosisService;
        this.taskScheduler = taskScheduler;
        this.autoDiagnosisExecutor = autoDiagnosisExecutor;
        this.manualWindowSeconds = manualWindowSeconds;
        this.manualPinnedWindowMaxAgeSeconds = manualPinnedWindowMaxAgeSeconds;
    }

    @Override
    public void handleSimulatorSnapshot(SimulatorSnapshotRequest request) {
        autoDiagnosisExecutor.execute(() -> runAutoSnapshotDiagnosis(request));
    }

    @Override
    public void handleEcuWindowRequest(EcuWindowRequest request) {
        autoDiagnosisExecutor.execute(() -> runAutoEcuWindowDiagnosis(request));
    }

    private void runAutoSnapshotDiagnosis(SimulatorSnapshotRequest request) {
        AiDiagnosisRequest aiDiagnosisRequest = simulatorSnapshotMapper.toAiDiagnosisRequest(request);
        DiagnosisEvaluation evaluation = diagnosisClient.evaluateDiagnosis(aiDiagnosisRequest);
        DiagnosisBundle diagnosisBundle = enrichAutoDiagnosisIfNeeded(aiDiagnosisRequest, evaluation);
        LightTelemetryMessage telemetry = toTelemetry(request);
        publishDiagnosis(
                telemetry,
                aiDiagnosisRequest,
                evaluation,
                diagnosisBundle.diagnosisResult(),
                diagnosisBundle.watchGuidance(),
                DiagnosisTriggerType.AUTO,
                null
        );
    }

    private void runAutoEcuWindowDiagnosis(EcuWindowRequest request) {
        AiDiagnosisRequest aiDiagnosisRequest = toAiDiagnosisRequest(request);
        DiagnosisEvaluation evaluation = diagnosisClient.evaluateDiagnosis(aiDiagnosisRequest);
        DiagnosisBundle diagnosisBundle = enrichAutoDiagnosisIfNeeded(aiDiagnosisRequest, evaluation);
        LightTelemetryMessage telemetry = buildWindowTelemetry(request);
        publishDiagnosis(
                telemetry,
                aiDiagnosisRequest,
                evaluation,
                diagnosisBundle.diagnosisResult(),
                diagnosisBundle.watchGuidance(),
                DiagnosisTriggerType.AUTO,
                null
        );
    }

    @Override
    public String handleManualDiagnosisRequest(ManualDiagnosisRequest request) {
        SimulatorLatestControl latestControl = simulatorClient.getLatestControl()
                .orElseThrow(() -> new ManualDiagnosisStartRejectedException(MANUAL_DIAGNOSIS_REJECTED_MESSAGE));

        Instant requestedAt = Instant.now();
        String jobId = UUID.randomUUID().toString();
        ManualDiagnosisJobContext context = buildManualDiagnosisJobContext(request, latestControl, jobId, requestedAt);
        Instant scheduledAt = context.mode() == ManualWindowMode.PINNED_LAST_WINDOW
                ? requestedAt
                : requestedAt.plusSeconds(manualWindowSeconds);

        taskScheduler.schedule(
                () -> runManualDiagnosisJob(context),
                scheduledAt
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
        DiagnosisEvaluation evaluation = diagnosisClient.evaluateDiagnosis(aiDiagnosisRequest);
        DiagnosisResult diagnosisResult = evaluation.diagnosisResult();
        LightTelemetryMessage telemetry = buildManualTelemetry(diagnosisWindow, context.requestedGear());
        publishDiagnosis(
                telemetry,
                aiDiagnosisRequest,
                evaluation,
                diagnosisResult,
                Optional.empty(),
                DiagnosisTriggerType.MANUAL,
                context.jobId()
        );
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

    private DiagnosisBundle enrichAutoDiagnosisIfNeeded(
            AiDiagnosisRequest aiDiagnosisRequest,
            DiagnosisEvaluation evaluation
    ) {
        DiagnosisResult diagnosisResult = evaluation.diagnosisResult();
        if (diagnosisResult.status() != VehicleStatus.WATCH) {
            return new DiagnosisBundle(diagnosisResult, Optional.empty());
        }

        StructuredDiagnosisGptResponse response = gptDiagnosisService.createAutoDiagnosis(aiDiagnosisRequest, evaluation);
        DiagnosisResult enriched = new DiagnosisResult(
                diagnosisResult.vehicleId(),
                diagnosisResult.timestamp(),
                VehicleStatus.WATCH,
                diagnosisResult.anomalyScore(),
                diagnosisResult.thresholdExcess(),
                toCauseCandidates(response.rankedCauses()),
                diagnosisResult.confidence(),
                diagnosisResult.evidence()
        );
        return new DiagnosisBundle(enriched, Optional.of(toWatchGuidance(response)));
    }

    private DashboardDiagnosisMessage publishDiagnosis(
            LightTelemetryMessage telemetry,
            AiDiagnosisRequest aiDiagnosisRequest,
            DiagnosisEvaluation diagnosisEvaluation,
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
        diagnosisContextService.save(buildDiagnosisContext(
                diagnosisMessage.diagnosisId(),
                aiDiagnosisRequest,
                diagnosisEvaluation,
                diagnosisResult
        ));

        dashboardPushService.pushLightTelemetry(telemetry);
        dashboardPushService.pushDiagnosis(diagnosisMessage);
        dashboardPushService.pushDashboardCompatibility(
                dashboardCompatibilityMapper.toCompatibilityMessage(telemetry, diagnosisResult, watchGuidance)
        );
        return diagnosisMessage;
    }

    private DiagnosisContext buildDiagnosisContext(
            String diagnosisId,
            AiDiagnosisRequest aiDiagnosisRequest,
            DiagnosisEvaluation diagnosisEvaluation,
            DiagnosisResult diagnosisResult
    ) {
        Map<String, Double> initialEcuScores = detailedDiagnosisScoreCalculator.buildInitialEcuScores(diagnosisEvaluation);
        Map<String, Double> causeScores = extractCauseScores(diagnosisResult.causeCandidates());

        return new DiagnosisContext(
                diagnosisId,
                diagnosisEvaluation.diagnosisResult().vehicleId(),
                diagnosisEvaluation.diagnosisResult().timestamp(),
                diagnosisEvaluation.diagnosisResult().status(),
                toStoredProblemFeatures(diagnosisEvaluation.problemFeatures()),
                toStoredFeatureMap(diagnosisEvaluation.featureErrors()),
                toStoredFeatureMap(diagnosisEvaluation.featureThresholds()),
                initialEcuScores,
                causeScores,
                diagnosisResult.causeCandidates(),
                diagnosisEvaluation.diagnosisResult().evidence(),
                aiDiagnosisRequest.samples().stream()
                        .map(AiDiagnosisSample::modelFeatures)
                        .map(this::sanitizeModelFeatures)
                        .toList()
        );
    }

    private List<String> toStoredProblemFeatures(List<String> rawFeatures) {
        return rawFeatures.stream()
                .map(DetailedDiagnosisFeatureCatalog::toCode)
                .filter(code -> code != null && !code.isBlank())
                .distinct()
                .toList();
    }

    private Map<String, Double> toStoredFeatureMap(Map<String, Double> rawFeatures) {
        Map<String, Double> mapped = new LinkedHashMap<>();
        rawFeatures.forEach((key, value) -> {
            String code = DetailedDiagnosisFeatureCatalog.toCode(key);
            if (code != null && value != null) {
                mapped.merge(code, value, Math::max);
            }
        });
        return Map.copyOf(mapped);
    }

    private Map<String, Double> sanitizeModelFeatures(Map<String, Double> rawFeatures) {
        if (rawFeatures == null || rawFeatures.isEmpty()) {
            return Map.of();
        }

        Map<String, Double> sanitized = new LinkedHashMap<>();
        rawFeatures.forEach((key, value) -> {
            if (key != null && value != null) {
                sanitized.put(key, value);
            }
        });
        return Map.copyOf(sanitized);
    }

    private Map<String, Double> extractCauseScores(List<CauseCandidate> causeCandidates) {
        if (causeCandidates == null || causeCandidates.isEmpty()) {
            return Map.of();
        }
        Map<String, Double> scores = new LinkedHashMap<>();
        for (CauseCandidate causeCandidate : causeCandidates) {
            if (causeCandidate == null || causeCandidate.code() == null || causeCandidate.code().isBlank()) {
                continue;
            }
            scores.put(causeCandidate.code(), causeCandidate.score() == null ? 0.0 : causeCandidate.score());
        }
        return Map.copyOf(scores);
    }

    private List<CauseCandidate> toCauseCandidates(List<GptRankedCause> rankedCauses) {
        if (rankedCauses == null) {
            return List.of();
        }
        return rankedCauses.stream()
                .map(cause -> new CauseCandidate(
                        normalizeCauseCode(cause.cause()),
                        cause.cause(),
                        resolveCauseScore(cause),
                        cause.rank(),
                        cause.priorityScore(),
                        cause.severityScore(),
                        cause.suspicionScore(),
                        cause.reason(),
                        cause.evidence() == null ? List.of() : cause.evidence(),
                        cause.checkItems() == null ? List.of() : cause.checkItems()
                ))
                .toList();
    }

    private WatchGuidance toWatchGuidance(StructuredDiagnosisGptResponse response) {
        List<String> checklist = response.rankedCauses() == null
                ? List.of()
                : response.rankedCauses().stream()
                .flatMap(cause -> (cause.checkItems() == null ? List.<String>of() : cause.checkItems()).stream())
                .distinct()
                .toList();

        return new WatchGuidance(
                checklist,
                response.summary(),
                response.actionGuide() == null ? List.of() : response.actionGuide(),
                null,
                response.disclaimer() == null || response.disclaimer().isBlank() ? response.summary() : response.disclaimer()
        );
    }

    private double resolveCauseScore(GptRankedCause cause) {
        if (cause.priorityScore() != null) {
            return cause.priorityScore();
        }
        if (cause.suspicionScore() != null) {
            return cause.suspicionScore();
        }
        if (cause.severityScore() != null) {
            return cause.severityScore();
        }
        return 0.0;
    }

    private String normalizeCauseCode(String cause) {
        if (cause == null || cause.isBlank()) {
            return "unknown";
        }
        return cause.trim().toLowerCase()
                .replace('/', '-')
                .replace(' ', '-');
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

    private record DiagnosisBundle(
            DiagnosisResult diagnosisResult,
            Optional<WatchGuidance> watchGuidance
    ) {
    }
}
