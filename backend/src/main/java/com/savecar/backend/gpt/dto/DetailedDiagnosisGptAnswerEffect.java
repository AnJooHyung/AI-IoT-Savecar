package com.savecar.backend.gpt.dto;

import java.util.Map;

public record DetailedDiagnosisGptAnswerEffect(
        Map<String, Integer> causeScoreDelta,
        Map<String, Double> sensorScoreDelta
) {
}
