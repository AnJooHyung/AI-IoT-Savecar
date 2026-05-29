package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class DetailedDiagnosisScoreCalculator {

    private static final double ECU_DELTA_MIN = -0.20;
    private static final double ECU_DELTA_MAX = 0.20;

    private static final Map<String, Double> EXHAUST_WEIGHTS = Map.of(
            DetailedDiagnosisFeatureCatalog.TIMING_ADVANCE, 0.24,
            DetailedDiagnosisFeatureCatalog.TURBO_BOOST, 0.22,
            DetailedDiagnosisFeatureCatalog.FUEL_FLOW_RATE_HOUR, 0.18,
            DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 0.12,
            DetailedDiagnosisFeatureCatalog.INTAKE_AIR_TEMPERATURE, 0.10,
            DetailedDiagnosisFeatureCatalog.ENGINE_RPM, 0.06,
            DetailedDiagnosisFeatureCatalog.ENGINE_LOAD, 0.04,
            DetailedDiagnosisFeatureCatalog.SPEED_OBD, 0.04
    );

    private static final Map<String, Double> COOLING_WEIGHTS = Map.of(
            DetailedDiagnosisFeatureCatalog.VOLTAGE, 0.35,
            DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 0.22,
            DetailedDiagnosisFeatureCatalog.INTAKE_AIR_TEMPERATURE, 0.14,
            DetailedDiagnosisFeatureCatalog.ENGINE_RPM, 0.10,
            DetailedDiagnosisFeatureCatalog.ENGINE_LOAD, 0.08,
            DetailedDiagnosisFeatureCatalog.SPEED_OBD, 0.11
    );

    public Map<String, Double> buildInitialEcuScores(DiagnosisEvaluation evaluation) {
        Map<String, Double> scores = new LinkedHashMap<>();
        Set<String> problemFeatures = Set.copyOf(remapFeatureKeys(evaluation.problemFeatures()).keySet());
        Map<String, Double> featureErrors = remapFeatureMap(evaluation.featureErrors());
        Map<String, Double> featureThresholds = remapFeatureMap(evaluation.featureThresholds());

        for (String feature : DetailedDiagnosisFeatureCatalog.trackedFeatures()) {
            double error = featureErrors.getOrDefault(feature, 0.0);
            double threshold = featureThresholds.getOrDefault(feature, 0.0);
            double severity = threshold > 0.0 ? Math.max(0.0, error / threshold - 1.0) : 0.0;
            if (problemFeatures.contains(feature)) {
                severity += 0.35;
            }
            if (severity > 0.0) {
                scores.put(feature, severity);
            }
        }

        if (!scores.isEmpty()) {
            return scores;
        }

        for (EvidenceItem evidenceItem : evaluation.diagnosisResult().evidence()) {
            String feature = DetailedDiagnosisFeatureCatalog.toCode(evidenceItem.signalName());
            if (feature == null) {
                continue;
            }
            double baseline = evidenceItem.baselineValue() == null || evidenceItem.baselineValue() == 0.0
                    ? 1.0
                    : Math.abs(evidenceItem.baselineValue());
            double deviation = evidenceItem.deviation() == null
                    ? Math.max(0.0, evidenceItem.observedValue() - baseline)
                    : Math.abs(evidenceItem.deviation());
            if (deviation > 0.0) {
                scores.put(feature, deviation / baseline);
            }
        }

        return scores;
    }

    public Map<String, Double> applyEcuDeltas(
            Map<String, Double> currentScores,
            Map<String, Double> ecuDeltas
    ) {
        Map<String, Double> updated = new LinkedHashMap<>(currentScores);
        for (Map.Entry<String, Double> entry : ecuDeltas.entrySet()) {
            String feature = entry.getKey();
            if (!DetailedDiagnosisFeatureCatalog.trackedFeatures().contains(feature)) {
                continue;
            }
            double delta = clamp(entry.getValue(), ECU_DELTA_MIN, ECU_DELTA_MAX);
            double current = updated.getOrDefault(feature, 0.0);
            updated.put(feature, Math.max(0.0, current + delta));
        }
        return updated;
    }

    public Map<String, Double> calculateScenarioScores(Map<String, Double> ecuProbabilities) {
        Map<String, Double> scenarioScores = new LinkedHashMap<>();
        scenarioScores.put(DetailedDiagnosisFeatureCatalog.EXHAUST, weightedScore(ecuProbabilities, EXHAUST_WEIGHTS));
        scenarioScores.put(DetailedDiagnosisFeatureCatalog.COOLING, weightedScore(ecuProbabilities, COOLING_WEIGHTS));
        return scenarioScores;
    }

    public Map<String, Double> normalizeEcuProbabilities(Map<String, Double> ecuScores) {
        return DetailedDiagnosisFeatureCatalog.normalizeToProbabilities(ecuScores);
    }

    public Map<String, Double> normalizeScenarioProbabilities(Map<String, Double> scenarioScores) {
        return DetailedDiagnosisFeatureCatalog.normalizeToProbabilities(scenarioScores);
    }

    private Map<String, Double> remapFeatureMap(Map<String, Double> raw) {
        Map<String, Double> remapped = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : raw.entrySet()) {
            String code = DetailedDiagnosisFeatureCatalog.toCode(entry.getKey());
            if (code != null && entry.getValue() != null) {
                remapped.merge(code, entry.getValue(), Math::max);
            }
        }
        return remapped;
    }

    private Map<String, String> remapFeatureKeys(List<String> rawKeys) {
        Map<String, String> remapped = new LinkedHashMap<>();
        for (String rawKey : rawKeys) {
            if (rawKey == null) {
                continue;
            }
            String code = DetailedDiagnosisFeatureCatalog.toCode(rawKey);
            if (code != null) {
                remapped.put(code, rawKey);
            }
        }
        return remapped;
    }

    private double weightedScore(Map<String, Double> ecuProbabilities, Map<String, Double> weights) {
        double total = 0.0;
        for (Map.Entry<String, Double> entry : weights.entrySet()) {
            total += ecuProbabilities.getOrDefault(entry.getKey(), 0.0) * entry.getValue();
        }
        return total;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
