package com.savecar.backend.diagnosis.detail;

import java.util.Map;

public record DetailedDiagnosisAnswerEffect(
        Map<String, Integer> causeScoreDelta,
        Map<String, Double> sensorScoreDelta
) {
}
