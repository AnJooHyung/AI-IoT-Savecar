package com.savecar.backend.gpt.dto;

import java.util.List;
import java.util.Map;

public record DetailedDiagnosisGptQuestion(
        String id,
        String text,
        List<String> choices,
        Map<String, DetailedDiagnosisGptAnswerEffect> answerEffects
) {
}
