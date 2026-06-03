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

    private static final double SENSOR_SCORE_MIN = 0.0;
    private static final double SENSOR_SCORE_MAX = 100.0;
    private static final double SENSOR_DELTA_MIN = -20.0;
    private static final double SENSOR_DELTA_MAX = 20.0;
    private static final int CAUSE_DELTA_MIN = -20;
    private static final int CAUSE_DELTA_MAX = 20;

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
                scores.put(feature, normalizeSensorScore(severity * 100.0));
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
                scores.put(feature, normalizeSensorScore((deviation / baseline) * 100.0));
            }
        }
        return scores;
    }

    public Map<String, Double> applySensorDeltas(
            Map<String, Double> currentScores,
            Map<String, Double> sensorDeltas
    ) {
        Map<String, Double> updated = new LinkedHashMap<>(currentScores);
        for (Map.Entry<String, Double> entry : sensorDeltas.entrySet()) {
            String feature = entry.getKey();
            if (!DetailedDiagnosisFeatureCatalog.trackedFeatures().contains(feature)) {
                continue;
            }
            double delta = clamp(entry.getValue(), SENSOR_DELTA_MIN, SENSOR_DELTA_MAX);
            double current = updated.getOrDefault(feature, 0.0);
            updated.put(feature, normalizeSensorScore(current + delta));
        }
        return updated;
    }

    public Map<String, Integer> applyCauseDeltas(
            Map<String, Integer> currentScores,
            Map<String, Integer> causeDeltas
    ) {
        Map<String, Integer> updated = new LinkedHashMap<>(currentScores);
        for (Map.Entry<String, Integer> entry : causeDeltas.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                continue;
            }
            int delta = clamp(entry.getValue(), CAUSE_DELTA_MIN, CAUSE_DELTA_MAX);
            int current = updated.getOrDefault(entry.getKey(), 0);
            updated.put(entry.getKey(), Math.max(0, current + delta));
        }
        return updated;
    }

    private Map<String, Double> remapFeatureMap(Map<String, Double> raw) {
        Map<String, Double> remapped = new LinkedHashMap<>();
        if (raw == null) {
            return remapped;
        }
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
        if (rawKeys == null) {
            return remapped;
        }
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

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private double normalizeSensorScore(double value) {
        return round(clamp(value, SENSOR_SCORE_MIN, SENSOR_SCORE_MAX));
    }
}
