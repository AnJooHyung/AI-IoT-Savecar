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
import java.time.Duration;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "savecar.diagnosis.mode", havingValue = "python-local")
public class PythonProcessDiagnosisClient implements DiagnosisClient {

    private static final String SCENARIO_DPF = "DPF_BLOCKAGE";
    private static final String SCENARIO_EXHAUST = "EXHAUST_CATALYST_OVERHEAT";
    private static final String SCENARIO_COOLING = "COOLING_DEGRADATION";
    private static final double WATCH_THRESHOLD = 0.42;

    private static final String FEATURE_COOLANT = "enginecoolanttemperaturec";
    private static final String FEATURE_INTAKE_AIR = "intakeairtemperaturec";
    private static final String FEATURE_TIMING_ADVANCE = "timingadvance";
    private static final String FEATURE_ENGINE_LOAD = "engineload";
    private static final String FEATURE_ENGINE_RPM = "enginerpmrpm";
    private static final String FEATURE_THROTTLE = "throttlepositionmanifold";
    private static final String FEATURE_FUEL_HOUR = "fuelflowratehourlhr";
    private static final String FEATURE_FUEL_MINUTE = "fuelflowrateminuteccmin";
    private static final String FEATURE_MANIFOLD = "intakemanifoldpressurepsi";
    private static final String FEATURE_TURBO = "turboboostvacuumgaugepsi";
    private static final String FEATURE_SPEED = "speedobdkmh";
    private static final String FEATURE_ENGINE_KW = "enginekwatthewheelskw";
    private static final String FEATURE_HORSEPOWER = "horsepoweratthewheelshp";
    private static final String FEATURE_VOLTAGE = "voltageobdadapterv";
    private static final String FEATURE_GPS_SPEED_DIFF = "gpsvsobdspeeddifferencekmh";

    private final ObjectMapper objectMapper;
    private final String pythonExecutable;
    private final String pythonRunnerPath;
    private final String aiPackageDir;
    private final String modelPath;
    private final Duration timeout;
    private final double localAnomalyRatioThreshold;
    private final int localProblemFeatureMinimum;

    public PythonProcessDiagnosisClient(
            ObjectMapper objectMapper,
            @Value("${savecar.diagnosis.python-executable:python}") String pythonExecutable,
            @Value("${savecar.diagnosis.python-runner-path:python/ai_runner.py}") String pythonRunnerPath,
            @Value("${savecar.diagnosis.ai-package-dir:C:/Capstone/AI}") String aiPackageDir,
            @Value("${savecar.diagnosis.model-path:C:/Capstone/AI/autoencoder_model.pth}") String modelPath,
            @Value("${savecar.diagnosis.process-timeout-seconds:20}") long timeoutSeconds,
            @Value("${savecar.diagnosis.local-anomaly-ratio-threshold:0.075}") double localAnomalyRatioThreshold,
            @Value("${savecar.diagnosis.local-problem-feature-minimum:4}") int localProblemFeatureMinimum
    ) {
        this.objectMapper = objectMapper;
        this.pythonExecutable = pythonExecutable;
        this.pythonRunnerPath = pythonRunnerPath;
        this.aiPackageDir = aiPackageDir;
        this.modelPath = modelPath;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.localAnomalyRatioThreshold = localAnomalyRatioThreshold;
        this.localProblemFeatureMinimum = localProblemFeatureMinimum;
    }

    @Override
    public DiagnosisResult requestDiagnosis(AiDiagnosisRequest request) {
        if (request.samples().isEmpty()) {
            return normalResult(request);
        }
        if (request.samples().stream().map(AiDiagnosisSample::modelFeatures).anyMatch(features -> features == null || features.isEmpty())) {
            return fallbackResult(request);
        }

        PythonPrediction prediction = invokePredictor(request.samples().stream().map(AiDiagnosisSample::modelFeatures).toList());
        NormalizedPrediction normalized = NormalizedPrediction.from(prediction);
        double anomalyRatio = prediction.windowError() / safeThreshold(prediction.windowThreshold());
        boolean anomalyTriggered = prediction.isAnomaly()
                || anomalyRatio >= localAnomalyRatioThreshold;

        double dpfScore = scoreDpf(normalized);
        double exhaustScore = scoreExhaust(normalized);
        double coolingScore = scoreCooling(normalized);

        Map<String, Double> scores = new LinkedHashMap<>();
        scores.put(SCENARIO_DPF, dpfScore);
        scores.put(SCENARIO_EXHAUST, exhaustScore);
        scores.put(SCENARIO_COOLING, coolingScore);

        Map.Entry<String, Double> top = scores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(Map.entry(SCENARIO_DPF, 0.0));

        if (!anomalyTriggered || top.getValue() < WATCH_THRESHOLD) {
            return new DiagnosisResult(
                    request.vehicleId(),
                    request.timestamp().toInstant(),
                    VehicleStatus.NORMAL,
                    clamp(anomalyRatio, 0.0, 0.49),
                    0.0,
                    List.of(),
                    anomalyTriggered ? 0.82 : 0.97,
                    buildAiEvidence(normalized, 3)
            );
        }

        double anomalyScore = clamp(Math.max(anomalyRatio, top.getValue()), 0.50, 0.99);
        double thresholdExcess = Math.max(0.0, prediction.windowError() - prediction.windowThreshold());
        List<CauseCandidate> causes = buildCauseCandidates(scores, top.getValue());
        List<EvidenceItem> evidence = buildScenarioEvidence(top.getKey(), normalized);

        return new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                VehicleStatus.WATCH,
                anomalyScore,
                thresholdExcess,
                causes,
                clamp(0.68 + top.getValue() * 0.28, 0.68, 0.98),
                evidence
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

    private DiagnosisResult fallbackResult(AiDiagnosisRequest request) {
        if (!request.scenarioActive() || "NORMAL".equalsIgnoreCase(request.scenarioId())) {
            return normalResult(request);
        }
        return new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                VehicleStatus.WATCH,
                0.74,
                0.18,
                List.of(new CauseCandidate(
                        request.scenarioId().toLowerCase(Locale.ROOT).replace('_', '-'),
                        localizeScenario(request.scenarioId()),
                        0.72
                )),
                0.72,
                List.of()
        );
    }

    private DiagnosisResult normalResult(AiDiagnosisRequest request) {
        return new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                VehicleStatus.NORMAL,
                0.04,
                0.0,
                List.of(),
                0.97,
                List.of()
        );
    }

    private double scoreDpf(NormalizedPrediction prediction) {
        double load = featureSeverity(prediction, FEATURE_ENGINE_LOAD);
        double manifold = featureSeverity(prediction, FEATURE_MANIFOLD);
        double turbo = featureSeverity(prediction, FEATURE_TURBO);
        double speed = featureSeverity(prediction, FEATURE_SPEED);
        double throttle = featureSeverity(prediction, FEATURE_THROTTLE);
        double fuelHour = featureSeverity(prediction, FEATURE_FUEL_HOUR);

        double score = clamp(
                0.30 * load
                        + 0.26 * manifold
                        + 0.22 * turbo
                        + 0.12 * fuelHour
                        + 0.06 * speed
                        + 0.04 * throttle,
                0.0,
                1.0
        );

        boolean representativeReady = load > 0.0 && manifold > 0.0 && turbo > 0.0;
        return representativeReady ? score : Math.min(score, 0.32);
    }

    private double scoreExhaust(NormalizedPrediction prediction) {
        double coolant = featureSeverity(prediction, FEATURE_COOLANT);
        double intake = featureSeverity(prediction, FEATURE_INTAKE_AIR);
        double timing = featureSeverity(prediction, FEATURE_TIMING_ADVANCE);
        double rpm = featureSeverity(prediction, FEATURE_ENGINE_RPM);
        double turbo = featureSeverity(prediction, FEATURE_TURBO);
        double load = featureSeverity(prediction, FEATURE_ENGINE_LOAD);
        double fuelHour = featureSeverity(prediction, FEATURE_FUEL_HOUR);

        double score = clamp(
                0.28 * timing
                        + 0.24 * coolant
                        + 0.20 * rpm
                        + 0.14 * intake
                        + 0.08 * turbo
                        + 0.04 * load
                        + 0.02 * fuelHour,
                0.0,
                1.0
        );

        boolean representativeReady = timing > 0.0 && coolant > 0.0 && rpm > 0.0;
        return representativeReady ? score : Math.min(score, 0.33);
    }

    private double scoreCooling(NormalizedPrediction prediction) {
        double coolant = featureSeverity(prediction, FEATURE_COOLANT);
        double intake = featureSeverity(prediction, FEATURE_INTAKE_AIR);
        double voltage = featureSeverity(prediction, FEATURE_VOLTAGE);
        double gpsDiff = featureSeverity(prediction, FEATURE_GPS_SPEED_DIFF);
        double rpm = featureSeverity(prediction, FEATURE_ENGINE_RPM);

        double score = clamp(
                0.34 * coolant
                        + 0.28 * intake
                        + 0.22 * voltage
                        + 0.14 * gpsDiff
                        + 0.02 * rpm,
                0.0,
                1.0
        );

        boolean representativeReady = coolant > 0.0 && intake > 0.0 && voltage > 0.0 && gpsDiff > 0.0;
        return representativeReady ? score : Math.min(score, 0.31);
    }

    private List<CauseCandidate> buildCauseCandidates(Map<String, Double> scores, double topScore) {
        List<Map.Entry<String, Double>> ordered = scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .toList();
        List<CauseCandidate> causes = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            Map.Entry<String, Double> entry = ordered.get(i);
            if (i == 0 || topScore - entry.getValue() <= 0.05) {
                causes.add(new CauseCandidate(
                        entry.getKey().toLowerCase(Locale.ROOT).replace('_', '-'),
                        localizeScenario(entry.getKey()),
                        clamp(entry.getValue(), 0.0, 1.0)
                ));
            }
        }
        return causes;
    }

    private List<EvidenceItem> buildScenarioEvidence(String scenario, NormalizedPrediction prediction) {
        Set<String> allowedFeatures = switch (scenario) {
            case SCENARIO_DPF -> Set.of(
                    FEATURE_ENGINE_LOAD,
                    FEATURE_MANIFOLD,
                    FEATURE_TURBO,
                    FEATURE_SPEED,
                    FEATURE_THROTTLE,
                    FEATURE_FUEL_HOUR
            );
            case SCENARIO_EXHAUST -> Set.of(
                    FEATURE_COOLANT,
                    FEATURE_INTAKE_AIR,
                    FEATURE_TURBO,
                    FEATURE_ENGINE_RPM,
                    FEATURE_ENGINE_LOAD,
                    FEATURE_TIMING_ADVANCE,
                    FEATURE_FUEL_HOUR
            );
            case SCENARIO_COOLING -> Set.of(
                    FEATURE_COOLANT,
                    FEATURE_INTAKE_AIR,
                    FEATURE_VOLTAGE,
                    FEATURE_GPS_SPEED_DIFF,
                    FEATURE_ENGINE_RPM
            );
            default -> Set.of();
        };

        List<EvidenceItem> evidence = prediction.featureErrors().entrySet().stream()
                .filter(entry -> allowedFeatures.contains(canonicalizeFeature(entry.getKey())))
                .sorted(Comparator.<Map.Entry<String, Double>>comparingDouble(entry -> featureSeverity(prediction, canonicalizeFeature(entry.getKey()))).reversed())
                .limit(5)
                .map(entry -> new EvidenceItem(
                        entry.getKey(),
                        entry.getValue(),
                        prediction.featureThresholds().getOrDefault(entry.getKey(), 0.0),
                        entry.getValue() - prediction.featureThresholds().getOrDefault(entry.getKey(), 0.0)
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

    private int countMatches(NormalizedPrediction prediction, Set<String> features) {
        int count = 0;
        for (String feature : features) {
            if (featureSeverity(prediction, feature) > 0.0) {
                count++;
            }
        }
        return count;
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
        if (!flagged && ratio < 0.98) {
            return 0.0;
        }
        return clamp(0.55 + Math.max(0.0, ratio - 1.0) * 0.35, 0.0, 1.0);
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
            case SCENARIO_DPF -> "DPF 막힘";
            case SCENARIO_EXHAUST -> "배기/촉매 과열";
            case SCENARIO_COOLING -> "냉각 성능 저하";
            default -> "정상 주행 상태";
        };
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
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
