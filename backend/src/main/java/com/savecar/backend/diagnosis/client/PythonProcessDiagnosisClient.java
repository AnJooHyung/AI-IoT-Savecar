package com.savecar.backend.diagnosis.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

    private static final String FEATURE_COOLANT = "enginecoolanttemperaturec";
    private static final String FEATURE_ENGINE_LOAD = "engineload";
    private static final String FEATURE_ENGINE_RPM = "enginerpmrpm";
    private static final String FEATURE_SPEED = "speedobdkmh";
    private static final String FEATURE_INTAKE_AIR = "intakeairtemperaturec";

    private static final String FEATURE_TIMING_ADVANCE = "timingadvance";
    private static final String FEATURE_TURBO = "turboboostvacuumgaugepsi";
    private static final String FEATURE_FUEL_HOUR = "fuelflowratehourlhr";
    private static final String FEATURE_VOLTAGE = "voltageobdadapterv";

    private static final Set<String> COMMON_FEATURES = Set.of(
            FEATURE_COOLANT,
            FEATURE_ENGINE_LOAD,
            FEATURE_ENGINE_RPM,
            FEATURE_SPEED,
            FEATURE_INTAKE_AIR
    );

    private static final Set<String> EXHAUST_DISCRIMINATORS = Set.of(
            FEATURE_TIMING_ADVANCE,
            FEATURE_TURBO,
            FEATURE_FUEL_HOUR
    );

    private static final Set<String> COOLING_DISCRIMINATORS = Set.of(
            FEATURE_VOLTAGE
    );

    private final ObjectMapper objectMapper;
    private final String pythonExecutable;
    private final String pythonRunnerPath;
    private final String aiPackageDir;
    private final String modelPath;
    private final Duration timeout;
    private final double localAnomalyRatioThreshold;

    public PythonProcessDiagnosisClient(
            ObjectMapper objectMapper,
            @Value("${savecar.diagnosis.python-executable:python}") String pythonExecutable,
            @Value("${savecar.diagnosis.python-runner-path:python/ai_runner.py}") String pythonRunnerPath,
            @Value("${savecar.diagnosis.ai-package-dir:C:/Capstone/AI}") String aiPackageDir,
            @Value("${savecar.diagnosis.model-path:C:/Capstone/AI/autoencoder_model.pth}") String modelPath,
            @Value("${savecar.diagnosis.process-timeout-seconds:20}") long timeoutSeconds,
            @Value("${savecar.diagnosis.local-anomaly-ratio-threshold:0.075}") double localAnomalyRatioThreshold
    ) {
        this.objectMapper = objectMapper;
        this.pythonExecutable = pythonExecutable;
        this.pythonRunnerPath = pythonRunnerPath;
        this.aiPackageDir = aiPackageDir;
        this.modelPath = modelPath;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.localAnomalyRatioThreshold = localAnomalyRatioThreshold;
    }

    @Override
    public DiagnosisResult requestDiagnosis(AiDiagnosisRequest request) {
        if (request.samples().isEmpty()) {
            return normalResult(request, List.of());
        }
        if (request.samples().stream().map(AiDiagnosisSample::modelFeatures).anyMatch(features -> features == null || features.isEmpty())) {
            return normalResult(request, List.of());
        }

        PythonPrediction prediction;
        try {
            prediction = invokePredictor(request.samples().stream().map(AiDiagnosisSample::modelFeatures).toList());
        } catch (IllegalStateException e) {
            logger.warn("Local AI model unavailable. Falling back to scenario-based diagnosis. scenarioId={}", request.scenarioId(), e);
            return fallbackResult(request);
        }
        NormalizedPrediction normalized = NormalizedPrediction.from(prediction);
        double anomalyRatio = prediction.windowError() / safeThreshold(prediction.windowThreshold());
        boolean anomalyTriggered = prediction.isAnomaly()
                || anomalyRatio >= localAnomalyRatioThreshold
                || !normalized.problemFeatures().isEmpty();

        if (!anomalyTriggered) {
            return normalResult(request, buildAiEvidence(normalized, 3));
        }

        double exhaustScore = scoreExhaust(normalized);
        double coolingScore = scoreCooling(normalized);

        ScenarioScore topScenario = exhaustScore >= coolingScore
                ? new ScenarioScore(SCENARIO_EXHAUST, exhaustScore)
                : new ScenarioScore(SCENARIO_COOLING, coolingScore);

        if (topScenario.score() < WATCH_THRESHOLD) {
            return normalResult(request, buildAiEvidence(normalized, 3));
        }

        double anomalyScore = clamp(Math.max(anomalyRatio, topScenario.score()), 0.50, 0.99);
        double thresholdExcess = Math.max(0.0, prediction.windowError() - prediction.windowThreshold());
        String scenarioCode = toCauseCode(topScenario.scenario());

        return new DiagnosisResult(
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
        );
    }

    private PythonPrediction invokePredictor(List<Map<String, Double>> window) {
        ProcessBuilder builder = new ProcessBuilder(
                pythonExecutable,
                resolveRunnerPath(),
                "--ai-package-dir",
                aiPackageDir,
                "--model-path",
                modelPath
        );
        builder.redirectErrorStream(false);

        try {
            Process process = builder.start();
            try (var stdin = process.getOutputStream()) {
                objectMapper.writeValue(stdin, Map.of("window", window));
            }

            boolean finished = process.waitFor(timeout.toSeconds(), java.util.concurrent.TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IllegalStateException("Local AI model process timed out.");
            }

            String stdout = readAll(process.getInputStream());
            String stderr = readAll(process.getErrorStream());
            if (process.exitValue() != 0) {
                throw new IllegalStateException("Local AI model process failed: " + stderr);
            }
            return objectMapper.readValue(stdout, PythonPrediction.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to start local AI model process.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for local AI model process.", e);
        }
    }

    private String resolveRunnerPath() {
        java.nio.file.Path path = java.nio.file.Path.of(pythonRunnerPath);
        return path.isAbsolute() ? path.toString() : path.toAbsolutePath().toString();
    }

    private String readAll(InputStream stream) throws IOException {
        return new String(stream.readAllBytes(), StandardCharsets.UTF_8).trim();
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
            case SCENARIO_EXHAUST -> "배기/촉매 과열";
            case SCENARIO_COOLING -> "냉각 성능 저하";
            default -> "정상 주행 상태";
        };
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record ScenarioScore(String scenario, double score) {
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
