package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.AiAirIntakeEcu;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiDrivingState;
import com.savecar.backend.diagnosis.dto.AiEngineEcu;
import com.savecar.backend.diagnosis.dto.AiExhaustEcu;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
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
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

/**
 * Orchestrates Track B auto/manual diagnosis. The main Track B path is the sequence-based
 * 10-second EcuWindow contract. Simulator scenario tags remain metadata only; diagnosis is
 * computed from the ECU signal sequence itself.
 */
@Service
public class DefaultDiagnosisOrchestrationService implements DiagnosisOrchestrationService {

    private static final String MANUAL_DIAGNOSIS_REJECTED_MESSAGE = "최근 유효한 주행 10초 데이터가 없어 수동 진단을 시작할 수 없습니다.";
    private static final String SCENARIO_DPF = "DPF_BLOCKAGE";
    private static final String SCENARIO_EXHAUST = "EXHAUST_CATALYST_OVERHEAT";
    private static final String SCENARIO_COOLING = "COOLING_DEGRADATION";
    private static final double WATCH_THRESHOLD = 0.58;

    private final DiagnosisClient diagnosisClient;
    private final GptEnrichmentService gptEnrichmentService;
    private final DashboardPushService dashboardPushService;
    private final SimulatorSnapshotMapper simulatorSnapshotMapper;
    private final DashboardDiagnosisMapper dashboardDiagnosisMapper;
    private final DashboardCompatibilityMapper dashboardCompatibilityMapper;
    private final SimulatorClient simulatorClient;
    private final DiagnosisHistoryService diagnosisHistoryService;
    private final TaskScheduler taskScheduler;
    private final String diagnosisMode;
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
            @Value("${savecar.diagnosis.mode:stub}") String diagnosisMode,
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
        this.diagnosisMode = diagnosisMode;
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
        DiagnosisResult diagnosisResult = useExternalDiagnosisForWindows()
                ? diagnosisClient.requestDiagnosis(aiDiagnosisRequest)
                : buildEcuWindowDiagnosis(request);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(
                diagnosisResult,
                aiDiagnosisRequest
        );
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

    private void runManualDiagnosisJob(ManualDiagnosisJobContext context) {
        EcuWindowRequest diagnosisWindow = switch (context.mode()) {
            case PINNED_LAST_WINDOW -> context.pinnedWindow();
            case LIVE_WINDOW -> resolveLiveDiagnosisWindow(context).orElse(null);
        };

        if (diagnosisWindow == null) {
            return;
        }

        AiDiagnosisRequest aiDiagnosisRequest = toAiDiagnosisRequest(diagnosisWindow);
        DiagnosisResult diagnosisResult = useExternalDiagnosisForWindows()
                ? diagnosisClient.requestDiagnosis(aiDiagnosisRequest)
                : buildEcuWindowDiagnosis(diagnosisWindow);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(
                diagnosisResult,
                aiDiagnosisRequest
        );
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

    private DiagnosisResult buildEcuWindowDiagnosis(EcuWindowRequest request) {
        WindowFeatures features = WindowFeatures.from(request);

        double dpfScore = scoreDpf(features);
        double exhaustScore = scoreExhaustOverheat(features);
        double coolingScore = scoreCooling(features);

        Map<String, Double> scores = new LinkedHashMap<>();
        scores.put(SCENARIO_DPF, dpfScore);
        scores.put(SCENARIO_EXHAUST, exhaustScore);
        scores.put(SCENARIO_COOLING, coolingScore);

        Map.Entry<String, Double> top = scores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(Map.entry("NORMAL", 0.0));

        boolean watch = top.getValue() >= WATCH_THRESHOLD;
        List<CauseCandidate> causes = watch ? buildCauseCandidates(scores, top.getValue()) : List.of();
        List<EvidenceItem> evidence = watch ? buildWatchEvidence(features, top.getKey()) : buildNormalEvidence(features);
        double confidence = watch ? clamp(top.getValue(), WATCH_THRESHOLD, 1.0) : 0.97;
        double anomalyScore = watch ? top.getValue() : 0.04;
        double thresholdExcess = watch ? Math.max(0.0, top.getValue() - WATCH_THRESHOLD) : 0.0;

        return new DiagnosisResult(
                request.vehicleId(),
                request.windowEnd().toInstant(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                anomalyScore,
                thresholdExcess,
                causes,
                confidence,
                evidence
        );
    }

    private double scoreDpf(WindowFeatures f) {
        double dpfDelta = normalize(f.derived("dpfBank1DeltaPressure").mean(), 4.2, 6.3);
        double exhaustPressure = normalize(f.derived("exhaustPressureBank1").mean(), 2.8, 4.1);
        double load = normalize(f.raw("engineLoad").mean(), 29.0, 42.0);
        double fuel = normalize(f.raw("fuelFlowRatePerHour").mean(), 5.0, 7.6);
        double manifold = normalize(f.raw("intakeManifoldPressure").mean(), 106.0, 118.0);
        double speedDrag = f.raw("throttlePosition").mean() > 20.0 && f.raw("speedObd").delta() <= 0.0 ? 1.0 : 0.0;
        double score = clamp(
                0.35 * dpfDelta
                        + 0.25 * exhaustPressure
                        + 0.20 * load
                        + 0.15 * fuel
                        + 0.03 * manifold
                        + 0.02 * speedDrag,
                0.0,
                1.0
        );
        boolean representativeReady = f.derivedCountAbove("dpfBank1DeltaPressure", 4.2) >= 5
                && f.derivedCountAbove("exhaustPressureBank1", 2.8) >= 4;
        return representativeReady ? score : Math.min(score, 0.44);
    }

    private double scoreExhaustOverheat(WindowFeatures f) {
        double dpfInlet = normalize(f.derived("dpfBank1InletTemperature").max(), 520.0, 700.0);
        double coolant = normalize(f.raw("engineCoolantTemperature").max(), 92.0, 100.0);
        double fuel = normalize(f.raw("fuelFlowRatePerHour").mean(), 5.5, 8.8);
        double load = normalize(f.raw("engineLoad").mean(), 28.0, 40.0);
        double rpm = normalize(f.raw("engineRpm").mean(), 2000.0, 2900.0);
        double intake = normalize(f.raw("intakeAirTemperature").mean(), 39.0, 47.0);
        double score = clamp(
                0.40 * dpfInlet
                        + 0.20 * coolant
                        + 0.15 * fuel
                        + 0.15 * load
                        + 0.05 * rpm
                        + 0.05 * intake,
                0.0,
                1.0
        );
        boolean representativeReady = f.derivedMaxConsecutiveAbove("dpfBank1InletTemperature", 520.0) >= 3
                && f.rawCountAbove("engineCoolantTemperature", 92.0) >= 3;
        boolean supportReady = f.rawCountAbove("fuelFlowRatePerHour", 5.5) >= 3
                || f.rawCountAbove("engineLoad", 28.0) >= 4;
        return representativeReady && supportReady ? score : Math.min(score, 0.46);
    }

    private double scoreCooling(WindowFeatures f) {
        double coolant = normalize(f.raw("engineCoolantTemperature").mean(), 90.0, 101.0);
        double coolantDelta = normalize(f.raw("engineCoolantTemperature").delta(), 3.0, 7.5);
        double intake = normalize(f.raw("intakeAirTemperature").mean(), 40.0, 50.0);
        double load = normalize(f.raw("engineLoad").mean(), 24.0, 36.0);
        double rpm = normalize(f.raw("engineRpm").mean(), 1700.0, 2500.0);
        double fuel = normalize(f.raw("fuelFlowRatePerHour").mean(), 4.5, 6.8);
        double score = clamp(
                0.35 * coolant
                        + 0.25 * coolantDelta
                        + 0.20 * intake
                        + 0.15 * load
                        + 0.03 * rpm
                        + 0.02 * fuel,
                0.0,
                1.0
        );
        boolean representativeReady = f.rawCountAbove("engineCoolantTemperature", 90.0) >= 5
                && f.raw("engineCoolantTemperature").delta() >= 3.0;
        return representativeReady ? score : Math.min(score, 0.45);
    }

    private List<CauseCandidate> buildCauseCandidates(Map<String, Double> scores, double topScore) {
        List<Map.Entry<String, Double>> ordered = scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .toList();
        List<CauseCandidate> candidates = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            Map.Entry<String, Double> entry = ordered.get(i);
            if (i == 0 || topScore - entry.getValue() <= 0.05) {
                candidates.add(new CauseCandidate(
                        entry.getKey().toLowerCase(Locale.ROOT).replace('_', '-'),
                        localizeScenario(entry.getKey()),
                        clamp(entry.getValue(), 0.0, 1.0)
                ));
            }
        }
        return candidates;
    }

    private List<EvidenceItem> buildWatchEvidence(WindowFeatures features, String topScenario) {
        return switch (topScenario) {
            case SCENARIO_DPF -> List.of(
                    evidence("engineLoad", features.raw("engineLoad").mean(), 30.0),
                    evidence("fuelFlowRate", features.raw("fuelFlowRatePerHour").mean(), 6.0),
                    evidence("intakeManifoldPressure", features.raw("intakeManifoldPressure").mean(), 106.0),
                    evidence("dpfBank1DeltaPressure", features.derived("dpfBank1DeltaPressure").mean(), 4.2),
                    evidence("exhaustPressureBank1", features.derived("exhaustPressureBank1").mean(), 2.8)
            );
            case SCENARIO_EXHAUST -> List.of(
                    evidence("engineLoad", features.raw("engineLoad").mean(), 32.0),
                    evidence("fuelFlowRate", features.raw("fuelFlowRatePerHour").mean(), 6.5),
                    evidence("coolantTemp", features.raw("engineCoolantTemperature").max(), 92.0),
                    evidence("rpm", features.raw("engineRpm").mean(), 2200.0),
                    evidence("dpfBank1InletTemperature", features.derived("dpfBank1InletTemperature").max(), 520.0)
            );
            case SCENARIO_COOLING -> List.of(
                    evidence("coolantTemp", features.raw("engineCoolantTemperature").mean(), 90.0),
                    evidence("engineLoad", features.raw("engineLoad").mean(), 26.0),
                    evidence("intakeAirTemp", features.raw("intakeAirTemperature").mean(), 40.0),
                    evidence("rpm", features.raw("engineRpm").mean(), 1800.0),
                    evidence("fuelFlowRate", features.raw("fuelFlowRatePerHour").mean(), 4.5)
            );
            default -> List.of();
        };
    }

    private List<EvidenceItem> buildNormalEvidence(WindowFeatures features) {
        return List.of(
                evidence("engineLoad", features.raw("engineLoad").mean(), 41.96),
                evidence("coolantTemp", features.raw("engineCoolantTemperature").mean(), 95.0),
                evidence("fuelFlowRate", features.raw("fuelFlowRatePerHour").mean(), 8.16)
        );
    }

    private EvidenceItem evidence(String signalName, double observed, double baseline) {
        return new EvidenceItem(signalName, observed, baseline, observed - baseline);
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
        List<AiDiagnosisSample> samples = new ArrayList<>(request.samples().size());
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

    private boolean useExternalDiagnosisForWindows() {
        return "python-local".equalsIgnoreCase(diagnosisMode) || "remote".equalsIgnoreCase(diagnosisMode);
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

    private static double normalize(double value, double threshold, double upperThreshold) {
        if (value <= threshold) {
            return 0.0;
        }
        if (value >= upperThreshold) {
            return 1.0;
        }
        return (value - threshold) / (upperThreshold - threshold);
    }

    private static double average(double... values) {
        if (values.length == 0) {
            return 0.0;
        }
        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.length;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private String localizeScenario(String scenarioCode) {
        return switch (scenarioCode) {
            case SCENARIO_DPF -> "DPF 막힘";
            case SCENARIO_EXHAUST -> "배기/촉매 과열";
            case SCENARIO_COOLING -> "냉각성능 저하";
            default -> "정상 주행 상태";
        };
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
            EcuWindowRequest pinnedWindow
    ) {
    }

    private record SignalStats(double mean, double max, double min, double last, double delta, double std) {
    }

    private static final class WindowFeatures {
        private final Map<String, SignalStats> raw;
        private final Map<String, SignalStats> derived;
        private final Map<String, double[]> rawSeries;
        private final Map<String, double[]> derivedSeries;

        private WindowFeatures(
                Map<String, SignalStats> raw,
                Map<String, SignalStats> derived,
                Map<String, double[]> rawSeries,
                Map<String, double[]> derivedSeries
        ) {
            this.raw = raw;
            this.derived = derived;
            this.rawSeries = rawSeries;
            this.derivedSeries = derivedSeries;
        }

        static WindowFeatures from(EcuWindowRequest request) {
            Map<String, SignalStats> raw = new HashMap<>();
            Map<String, SignalStats> derived = new HashMap<>();
            Map<String, double[]> rawSeries = new HashMap<>();
            Map<String, double[]> derivedSeries = new HashMap<>();

            addSeries(raw, rawSeries, "engineRpm", request.samples(), s -> s.rawSignals().engineRpm());
            addSeries(raw, rawSeries, "speedObd", request.samples(), s -> s.rawSignals().speedObd());
            addSeries(raw, rawSeries, "engineLoad", request.samples(), s -> s.rawSignals().engineLoad());
            addSeries(raw, rawSeries, "engineCoolantTemperature", request.samples(), s -> s.rawSignals().engineCoolantTemperature());
            addSeries(raw, rawSeries, "intakeAirTemperature", request.samples(), s -> s.rawSignals().intakeAirTemperature());
            addSeries(raw, rawSeries, "fuelFlowRatePerHour", request.samples(), s -> s.rawSignals().fuelFlowRatePerHour());
            addSeries(raw, rawSeries, "throttlePosition", request.samples(), s -> s.rawSignals().throttlePosition());
            addSeries(raw, rawSeries, "intakeManifoldPressure", request.samples(), s -> s.rawSignals().intakeManifoldPressure());

            addSeries(derived, derivedSeries, "egrCommanded", request.samples(), s -> s.derivedSignals().egrCommanded());
            addSeries(derived, derivedSeries, "egrError", request.samples(), s -> s.derivedSignals().egrError());
            addSeries(derived, derivedSeries, "exhaustPressureBank1", request.samples(), s -> s.derivedSignals().exhaustPressureBank1());
            addSeries(derived, derivedSeries, "dpfBank1DeltaPressure", request.samples(), s -> s.derivedSignals().dpfBank1DeltaPressure());
            addSeries(derived, derivedSeries, "dpfBank1InletTemperature", request.samples(), s -> s.derivedSignals().dpfBank1InletTemperature());
            addSeries(derived, derivedSeries, "massAirFlowRate", request.samples(), s -> s.derivedSignals().massAirFlowRate());
            addSeries(derived, derivedSeries, "acceleratorPedalPositionD", request.samples(), s -> s.derivedSignals().acceleratorPedalPositionD());

            return new WindowFeatures(raw, derived, rawSeries, derivedSeries);
        }

        SignalStats raw(String name) {
            return raw.get(name);
        }

        SignalStats derived(String name) {
            return derived.get(name);
        }

        int rawCountAbove(String name, double threshold) {
            return countAbove(rawSeries.get(name), threshold);
        }

        int derivedCountAbove(String name, double threshold) {
            return countAbove(derivedSeries.get(name), threshold);
        }

        int rawMaxConsecutiveAbove(String name, double threshold) {
            return maxConsecutiveAbove(rawSeries.get(name), threshold);
        }

        int derivedMaxConsecutiveAbove(String name, double threshold) {
            return maxConsecutiveAbove(derivedSeries.get(name), threshold);
        }

        private static void addSeries(
                Map<String, SignalStats> statsMap,
                Map<String, double[]> seriesMap,
                String name,
                List<EcuWindowSample> samples,
                ToDoubleFunction<EcuWindowSample> getter
        ) {
            double[] values = samples.stream().mapToDouble(getter).toArray();
            statsMap.put(name, stats(values));
            seriesMap.put(name, values);
        }

        private static int countAbove(double[] values, double threshold) {
            int count = 0;
            for (double value : values) {
                if (value > threshold) {
                    count++;
                }
            }
            return count;
        }

        private static int maxConsecutiveAbove(double[] values, double threshold) {
            int best = 0;
            int current = 0;
            for (double value : values) {
                if (value > threshold) {
                    current++;
                    best = Math.max(best, current);
                } else {
                    current = 0;
                }
            }
            return best;
        }

        private static SignalStats stats(List<EcuWindowSample> samples, ToDoubleFunction<EcuWindowSample> getter) {
            return stats(samples.stream().mapToDouble(getter).toArray());
        }

        private static SignalStats stats(double[] values) {
            double sum = 0.0;
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (double value : values) {
                sum += value;
                min = Math.min(min, value);
                max = Math.max(max, value);
            }
            double mean = sum / values.length;
            double varianceSum = 0.0;
            for (double value : values) {
                varianceSum += Math.pow(value - mean, 2);
            }
            double std = Math.sqrt(varianceSum / values.length);
            return new SignalStats(mean, max, min, values[values.length - 1], values[values.length - 1] - values[0], std);
        }
    }
}
