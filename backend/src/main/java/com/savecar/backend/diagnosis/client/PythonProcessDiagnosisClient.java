package com.savecar.backend.diagnosis.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
@ConditionalOnProperty(name = "savecar.diagnosis.mode", havingValue = "python-local")
public class PythonProcessDiagnosisClient implements DiagnosisClient {

    private static final Logger logger = LoggerFactory.getLogger(PythonProcessDiagnosisClient.class);

    private static final String SCENARIO_EXHAUST = "EXHAUST_CATALYST_OVERHEAT";
    private static final String SCENARIO_COOLING = "COOLING_DEGRADATION";
    private static final double WATCH_THRESHOLD = 0.40;
    private static final double PASSIVE_WATCH_THRESHOLD = 0.60;

    private static final String FEATURE_COOLANT = "enginecoolanttemperaturec";
    private static final String FEATURE_ENGINE_LOAD = "engineload";
    private static final String FEATURE_ENGINE_RPM = "enginerpmrpm";
    private static final String FEATURE_SPEED = "speedobdkmh";
    private static final String FEATURE_INTAKE_AIR = "intakeairtemperaturec";

    private static final String FEATURE_TIMING_ADVANCE = "timingadvance";
    private static final String FEATURE_TURBO = "turboboostvacuumgaugepsi";
    private static final String FEATURE_FUEL_HOUR = "fuelflowratehourlhr";
    private static final String FEATURE_VOLTAGE = "voltageobdadapterv";

    private final ObjectMapper objectMapper;
    private final String pythonExecutable;
    private final String pythonRunnerPath;
    private final String aiPackageDir;
    private final String modelPath;
    private final Duration responseTimeout;
    private final Duration startupTimeout;
    private final double localAnomalyRatioThreshold;
    private final Object workerMonitor = new Object();
    private final ExecutorService workerReadExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "savecar-ai-worker-read");
        thread.setDaemon(true);
        return thread;
    });

    private WorkerSession workerSession;

    public PythonProcessDiagnosisClient(
            ObjectMapper objectMapper,
            @Value("${savecar.diagnosis.python-executable:python}") String pythonExecutable,
            @Value("${savecar.diagnosis.python-runner-path:python/ai_runner.py}") String pythonRunnerPath,
            @Value("${savecar.diagnosis.ai-package-dir:C:/Capstone/AI}") String aiPackageDir,
            @Value("${savecar.diagnosis.model-path:C:/Capstone/AI/autoencoder_model.pth}") String modelPath,
            @Value("${savecar.diagnosis.process-timeout-seconds:20}") long responseTimeoutSeconds,
            @Value("${savecar.diagnosis.worker-startup-timeout-seconds:120}") long startupTimeoutSeconds,
            @Value("${savecar.diagnosis.local-anomaly-ratio-threshold:0.075}") double localAnomalyRatioThreshold
    ) {
        this.objectMapper = objectMapper;
        this.pythonExecutable = pythonExecutable;
        this.pythonRunnerPath = pythonRunnerPath;
        this.aiPackageDir = aiPackageDir;
        this.modelPath = modelPath;
        this.responseTimeout = Duration.ofSeconds(responseTimeoutSeconds);
        this.startupTimeout = Duration.ofSeconds(startupTimeoutSeconds);
        this.localAnomalyRatioThreshold = localAnomalyRatioThreshold;
    }

    @PostConstruct
    void warmUpWorker() {
        try {
            synchronized (workerMonitor) {
                ensureWorkerSessionLocked();
            }
        } catch (RuntimeException exception) {
            synchronized (workerMonitor) {
                destroyWorkerLocked();
            }
            logger.warn("Local AI worker warm-up failed during startup. The worker will be retried lazily on first diagnosis request.", exception);
        }
    }

    @PreDestroy
    void shutdownWorker() {
        synchronized (workerMonitor) {
            destroyWorkerLocked();
        }
        workerReadExecutor.shutdownNow();
    }

    @Override
    public DiagnosisEvaluation evaluateDiagnosis(AiDiagnosisRequest request) {
        if (request.samples().isEmpty()) {
            return DiagnosisEvaluation.fromResult(normalResult(request, List.of()));
        }
        if (request.samples().stream().map(AiDiagnosisSample::modelFeatures).anyMatch(features -> features == null || features.isEmpty())) {
            return DiagnosisEvaluation.fromResult(normalResult(request, List.of()));
        }

        PythonPrediction prediction;
        try {
            prediction = invokePredictor(request.samples().stream().map(AiDiagnosisSample::modelFeatures).toList());
        } catch (IllegalStateException e) {
            logger.warn("Local AI model unavailable. Falling back to scenario-based diagnosis. scenarioId={}", request.scenarioId(), e);
            return DiagnosisEvaluation.fromResult(fallbackResult(request));
        }
        NormalizedPrediction normalized = NormalizedPrediction.from(prediction);
        double anomalyRatio = prediction.windowError() / safeThreshold(prediction.windowThreshold());
        boolean anomalyTriggered = prediction.isAnomaly()
                || anomalyRatio >= localAnomalyRatioThreshold
                || (request.scenarioActive() && !normalized.problemFeatures().isEmpty());

        if (!anomalyTriggered) {
            return new DiagnosisEvaluation(
                    normalResult(request, buildAiEvidence(normalized, 3)),
                    List.copyOf(prediction.problemFeatures()),
                    Map.copyOf(prediction.featureErrors()),
                    Map.copyOf(prediction.featureThresholds())
            );
        }

        double exhaustScore = scoreExhaust(normalized);
        double coolingScore = scoreCooling(normalized);

        ScenarioScore topScenario = exhaustScore >= coolingScore
                ? new ScenarioScore(SCENARIO_EXHAUST, exhaustScore)
                : new ScenarioScore(SCENARIO_COOLING, coolingScore);

        if (!shouldPromoteToWatch(request, normalized, anomalyRatio, topScenario)) {
            return new DiagnosisEvaluation(
                    normalResult(request, buildAiEvidence(normalized, 3)),
                    List.copyOf(prediction.problemFeatures()),
                    Map.copyOf(prediction.featureErrors()),
                    Map.copyOf(prediction.featureThresholds())
            );
        }

        double anomalyScore = clamp(Math.max(anomalyRatio, topScenario.score()), 0.50, 0.99);
        double thresholdExcess = Math.max(0.0, prediction.windowError() - prediction.windowThreshold());
        String scenarioCode = toCauseCode(topScenario.scenario());

        return new DiagnosisEvaluation(
                new DiagnosisResult(
                        request.vehicleId(),
                        request.timestamp().toInstant(),
                        VehicleStatus.WATCH,
                        anomalyScore,
                        thresholdExcess,
                        List.of(new CauseCandidate(
                                scenarioCode,
                                localizeScenario(topScenario.scenario()),
                                clamp(topScenario.score(), 0.0, 1.0)
                        )),
                        clamp(0.70 + topScenario.score() * 0.25, 0.70, 0.98),
                        buildScenarioEvidence(topScenario.scenario(), normalized)
                ),
                List.copyOf(prediction.problemFeatures()),
                Map.copyOf(prediction.featureErrors()),
                Map.copyOf(prediction.featureThresholds())
        );
    }

    private PythonPrediction invokePredictor(List<Map<String, Double>> window) {
        synchronized (workerMonitor) {
            return invokePredictorLocked(window, true);
        }
    }

    private PythonPrediction invokePredictorLocked(List<Map<String, Double>> window, boolean allowRetry) {
        WorkerSession session = ensureWorkerSessionLocked();
        try {
            session.stdin().write(objectMapper.writeValueAsString(Map.of("window", window)));
            session.stdin().newLine();
            session.stdin().flush();

            String responseLine = readWorkerLine(session);
            JsonNode response = objectMapper.readTree(responseLine);
            if (response.hasNonNull("error")) {
                throw new IllegalStateException("Local AI model process failed: " + response.get("error").asText());
            }
            return objectMapper.treeToValue(response, PythonPrediction.class);
        } catch (IOException e) {
            destroyWorkerLocked();
            if (allowRetry) {
                return invokePredictorLocked(window, false);
            }
            throw new IllegalStateException("Local AI model process failed.", e);
        }
    }

    private WorkerSession ensureWorkerSessionLocked() {
        if (workerSession != null && workerSession.process().isAlive()) {
            return workerSession;
        }
        workerSession = startWorker();
        return workerSession;
    }

    private WorkerSession startWorker() {
        ProcessBuilder builder = new ProcessBuilder(
                pythonExecutable,
                "-u",
                resolveRunnerPath(),
                "--server",
                "--ai-package-dir",
                aiPackageDir,
                "--model-path",
                modelPath
        );
        builder.redirectErrorStream(true);

        try {
            Process process = builder.start();
            WorkerSession session = new WorkerSession(
                    process,
                    new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8)),
                    new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
            );

            String readyLine = readWorkerLine(session, startupTimeout);
            JsonNode ready = objectMapper.readTree(readyLine);
            if (!"ready".equals(ready.path("status").asText())) {
                destroyWorker(session);
                throw new IllegalStateException("Local AI model worker failed to initialize: " + readyLine);
            }
            return session;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to start local AI model process.", e);
        }
    }

    private String readWorkerLine(WorkerSession session) throws IOException {
        return readWorkerLine(session, responseTimeout);
    }

    private String readWorkerLine(WorkerSession session, Duration timeout) throws IOException {
        Future<String> future = workerReadExecutor.submit(session.stdout()::readLine);
        try {
            String line = future.get(timeout.toSeconds(), TimeUnit.SECONDS);
            if (line == null || line.isBlank()) {
                throw new IOException("Local AI model worker exited before returning a response.");
            }
            return line;
        } catch (java.util.concurrent.TimeoutException e) {
            future.cancel(true);
            throw new IOException("Local AI model worker timed out.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for local AI model worker response.", e);
        } catch (java.util.concurrent.ExecutionException e) {
            throw new IOException("Failed while reading local AI model worker response.", e.getCause());
        }
    }

    private void destroyWorkerLocked() {
        if (workerSession == null) {
            return;
        }
        destroyWorker(workerSession);
        workerSession = null;
    }

    private void destroyWorker(WorkerSession session) {
        try {
            session.stdin().close();
        } catch (IOException ignored) {
        }
        try {
            session.stdout().close();
        } catch (IOException ignored) {
        }
        session.process().destroy();
        try {
            if (!session.process().waitFor(1, TimeUnit.SECONDS)) {
                session.process().destroyForcibly();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            session.process().destroyForcibly();
        }
    }

    private String resolveRunnerPath() {
        java.nio.file.Path path = java.nio.file.Path.of(pythonRunnerPath);
        return path.isAbsolute() ? path.toString() : path.toAbsolutePath().toString();
    }

    private DiagnosisResult normalResult(AiDiagnosisRequest request, List<EvidenceItem> evidence) {
        return new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                VehicleStatus.NORMAL,
                0.04,
                0.0,
                List.of(),
                0.97,
                evidence
        );
    }

    private DiagnosisResult fallbackResult(AiDiagnosisRequest request) {
        if (!request.scenarioActive()) {
            return normalResult(request, List.of());
        }

        String scenario = switch (request.scenarioId()) {
            case SCENARIO_EXHAUST -> SCENARIO_EXHAUST;
            case SCENARIO_COOLING -> SCENARIO_COOLING;
            default -> null;
        };

        if (scenario == null) {
            return normalResult(request, List.of());
        }

        return new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                VehicleStatus.WATCH,
                0.82,
                0.18,
                List.of(new CauseCandidate(
                        toCauseCode(scenario),
                        localizeScenario(scenario),
                        0.82
                )),
                0.88,
                buildFallbackEvidence(request, scenario)
        );
    }

    private boolean shouldPromoteToWatch(
            AiDiagnosisRequest request,
            NormalizedPrediction prediction,
            double anomalyRatio,
            ScenarioScore topScenario
    ) {
        double threshold = request.scenarioActive() ? WATCH_THRESHOLD : PASSIVE_WATCH_THRESHOLD;
        if (topScenario.score() < threshold) {
            return false;
        }

        if (SCENARIO_EXHAUST.equals(topScenario.scenario()) && !hasExhaustDiscriminator(prediction)) {
            return false;
        }

        if (!request.scenarioActive()) {
            return prediction.raw().isAnomaly() || anomalyRatio >= Math.max(localAnomalyRatioThreshold, 0.20);
        }

        return true;
    }

    private List<EvidenceItem> buildFallbackEvidence(AiDiagnosisRequest request, String scenario) {
        if (request.samples().isEmpty() || request.samples().get(request.samples().size() - 1).modelFeatures() == null) {
            return List.of();
        }

        Map<String, Double> latestFeatures = request.samples().get(request.samples().size() - 1).modelFeatures();
        Set<String> allowedFeatures = switch (scenario) {
            case SCENARIO_EXHAUST -> orderedSet(
                    "TimingAdvance(\u00B0)",
                    "TurboBoost&VacuumGauge(psi)",
                    "FuelFlowRate/Hour(l/hr)",
                    "EngineCoolantTemperature(\u00B0C)",
                    "EngineLoad(%)"
            );
            case SCENARIO_COOLING -> orderedSet(
                    "Voltage(OBDAdapter)(V)",
                    "EngineCoolantTemperature(\u00B0C)",
                    "IntakeAirTemperature(\u00B0C)",
                    "EngineLoad(%)",
                    "EngineRPM(RPM)"
            );
            default -> Set.of();
        };

        return allowedFeatures.stream()
                .filter(latestFeatures::containsKey)
                .limit(4)
                .map(feature -> new EvidenceItem(feature, latestFeatures.get(feature), 0.0, latestFeatures.get(feature)))
                .toList();
    }

    private double scoreExhaust(NormalizedPrediction prediction) {
        double timing = featureSeverity(prediction, FEATURE_TIMING_ADVANCE);
        double turbo = featureSeverity(prediction, FEATURE_TURBO);
        double fuel = featureSeverity(prediction, FEATURE_FUEL_HOUR);

        double coolant = featureSeverity(prediction, FEATURE_COOLANT);
        double load = featureSeverity(prediction, FEATURE_ENGINE_LOAD);
        double rpm = featureSeverity(prediction, FEATURE_ENGINE_RPM);
        double speed = featureSeverity(prediction, FEATURE_SPEED);
        double intake = featureSeverity(prediction, FEATURE_INTAKE_AIR);

        double discriminatorScore = clamp(
                0.45 * timing
                        + 0.35 * turbo
                        + 0.20 * fuel,
                0.0,
                1.0
        );
        double commonSupport = clamp(
                0.28 * coolant
                        + 0.24 * intake
                        + 0.20 * rpm
                        + 0.16 * load
                        + 0.12 * speed,
                0.0,
                1.0
        );
        double score = clamp(0.75 * discriminatorScore + 0.25 * commonSupport, 0.0, 1.0);
        return hasExhaustDiscriminator(prediction) ? score : Math.min(score, 0.32);
    }

    private double scoreCooling(NormalizedPrediction prediction) {
        double voltage = featureSeverity(prediction, FEATURE_VOLTAGE);
        double coolant = featureSeverity(prediction, FEATURE_COOLANT);
        double load = featureSeverity(prediction, FEATURE_ENGINE_LOAD);
        double rpm = featureSeverity(prediction, FEATURE_ENGINE_RPM);
        double speed = featureSeverity(prediction, FEATURE_SPEED);
        double intake = featureSeverity(prediction, FEATURE_INTAKE_AIR);

        double support = clamp(
                0.30 * coolant
                        + 0.22 * intake
                        + 0.18 * load
                        + 0.16 * rpm
                        + 0.14 * speed,
                0.0,
                1.0
        );
        double score = clamp(0.68 * voltage + 0.32 * support, 0.0, 1.0);
        return voltage > 0.0 ? score : Math.min(score, 0.32);
    }

    private boolean hasExhaustDiscriminator(NormalizedPrediction prediction) {
        return featureSeverity(prediction, FEATURE_TIMING_ADVANCE) > 0.0
                || featureSeverity(prediction, FEATURE_TURBO) > 0.0
                || featureSeverity(prediction, FEATURE_FUEL_HOUR) > 0.0;
    }

    private List<EvidenceItem> buildScenarioEvidence(String scenario, NormalizedPrediction prediction) {
        Set<String> allowedFeatures = switch (scenario) {
            case SCENARIO_EXHAUST -> orderedSet(
                    FEATURE_TIMING_ADVANCE,
                    FEATURE_TURBO,
                    FEATURE_FUEL_HOUR,
                    FEATURE_COOLANT,
                    FEATURE_ENGINE_LOAD,
                    FEATURE_ENGINE_RPM,
                    FEATURE_SPEED,
                    FEATURE_INTAKE_AIR
            );
            case SCENARIO_COOLING -> orderedSet(
                    FEATURE_VOLTAGE,
                    FEATURE_COOLANT,
                    FEATURE_ENGINE_LOAD,
                    FEATURE_ENGINE_RPM,
                    FEATURE_SPEED,
                    FEATURE_INTAKE_AIR
            );
            default -> Set.of();
        };

        List<EvidenceItem> evidence = prediction.raw().featureErrors().entrySet().stream()
                .filter(entry -> allowedFeatures.contains(canonicalizeFeature(entry.getKey())))
                .sorted(Comparator.<Map.Entry<String, Double>>comparingDouble(entry -> featureSeverity(prediction, canonicalizeFeature(entry.getKey()))).reversed())
                .limit(5)
                .map(entry -> new EvidenceItem(
                        entry.getKey(),
                        entry.getValue(),
                        prediction.raw().featureThresholds().getOrDefault(entry.getKey(), 0.0),
                        entry.getValue() - prediction.raw().featureThresholds().getOrDefault(entry.getKey(), 0.0)
                ))
                .toList();

        return evidence.isEmpty() ? buildAiEvidence(prediction, 3) : evidence;
    }

    private List<EvidenceItem> buildAiEvidence(NormalizedPrediction prediction, int limit) {
        return prediction.raw().featureErrors().entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(limit)
                .map(entry -> new EvidenceItem(
                        entry.getKey(),
                        entry.getValue(),
                        prediction.raw().featureThresholds().getOrDefault(entry.getKey(), 0.0),
                        entry.getValue() - prediction.raw().featureThresholds().getOrDefault(entry.getKey(), 0.0)
                ))
                .toList();
    }

    private double featureSeverity(NormalizedPrediction prediction, String feature) {
        double error = prediction.featureErrors().getOrDefault(feature, 0.0);
        double threshold = prediction.featureThresholds().getOrDefault(feature, 0.0);
        boolean flagged = prediction.problemFeatures().contains(feature);

        if (!flagged && error <= 0.0) {
            return 0.0;
        }
        if (threshold <= 0.0) {
            return flagged ? 0.60 : 0.0;
        }

        double ratio = error / threshold;
        if (!flagged && ratio < 1.0) {
            return 0.0;
        }

        double base = flagged ? 0.58 : 0.32;
        return clamp(base + Math.max(0.0, ratio - 1.0) * 0.35, 0.0, 1.0);
    }

    private static Set<String> orderedSet(String... values) {
        Set<String> set = new LinkedHashSet<>();
        for (String value : values) {
            set.add(value);
        }
        return set;
    }

    private static String toCauseCode(String scenario) {
        return scenario.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static String canonicalizeFeature(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKD);
        StringBuilder builder = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (Character.isLetterOrDigit(ch)) {
                builder.append(Character.toLowerCase(ch));
            }
        }
        return builder.toString();
    }

    private double safeThreshold(double threshold) {
        return threshold <= 0.0 ? 1.0 : threshold;
    }

    private String localizeScenario(String code) {
        return switch (code) {
            case SCENARIO_EXHAUST -> "\uBC30\uAE30/\uCD09\uB9E4 \uACFC\uC5F4";
            case SCENARIO_COOLING -> "\uB0C9\uAC01 \uC131\uB2A5 \uC800\uD558";
            default -> "\uC815\uC0C1 \uC8FC\uD589 \uC0C1\uD0DC";
        };
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record ScenarioScore(String scenario, double score) {
    }

    private record WorkerSession(
            Process process,
            BufferedWriter stdin,
            BufferedReader stdout
    ) {
    }

    private record PythonPrediction(
            @JsonProperty("is_anomaly") boolean isAnomaly,
            @JsonProperty("window_error") double windowError,
            @JsonProperty("window_threshold") double windowThreshold,
            @JsonProperty("problem_features") List<String> problemFeatures,
            @JsonProperty("feature_errors") Map<String, Double> featureErrors,
            @JsonProperty("feature_thresholds") Map<String, Double> featureThresholds
    ) {
    }

    private record NormalizedPrediction(
            PythonPrediction raw,
            Map<String, Double> featureErrors,
            Map<String, Double> featureThresholds,
            Set<String> problemFeatures
    ) {
        private static NormalizedPrediction from(PythonPrediction raw) {
            Map<String, Double> canonicalErrors = new LinkedHashMap<>();
            raw.featureErrors().forEach((key, value) ->
                    canonicalErrors.merge(canonicalizeFeature(key), value, Math::max)
            );

            Map<String, Double> canonicalThresholds = new LinkedHashMap<>();
            raw.featureThresholds().forEach((key, value) ->
                    canonicalThresholds.merge(canonicalizeFeature(key), value, Math::max)
            );

            Set<String> canonicalProblemFeatures = raw.problemFeatures().stream()
                    .map(PythonProcessDiagnosisClient::canonicalizeFeature)
                    .collect(java.util.stream.Collectors.toSet());

            return new NormalizedPrediction(raw, canonicalErrors, canonicalThresholds, canonicalProblemFeatures);
        }
    }
}
