package com.savecar.backend.diagnosis.detail;

import java.util.List;
import java.util.Map;

public record DetailedDiagnosisQuestion(
        String id,
        String text,
        List<DetailedDiagnosisAnswerChoice> choices,
        Map<DetailedDiagnosisAnswerChoice, DetailedDiagnosisAnswerEffect> answerEffects
) {
}
