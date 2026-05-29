package com.savecar.backend.diagnosis.detail;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record DetailedDiagnosisSession(
        String sessionId,
        String diagnosisId,
        String vehicleId,
        Instant startedAt,
        DetailedDiagnosisSessionStatus status,
        int currentQuestionIndex,
        List<DetailedDiagnosisQuestion> questions,
        List<DetailedDiagnosisAnswerRecord> answers,
        Map<String, Double> ecuScores,
        Map<String, Double> ecuProbabilities,
        Map<String, Double> scenarioScores,
        Map<String, Double> scenarioProbabilities,
        DetailedDiagnosisFinalResult finalResult
) {
}
