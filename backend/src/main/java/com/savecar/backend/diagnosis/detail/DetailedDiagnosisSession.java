package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.diagnosis.dto.CauseCandidate;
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
        Map<String, Double> sensorScores,
        Map<String, Integer> causeScores,
        String primaryScenarioCode,
        String primaryScenarioLabel,
        List<CauseCandidate> rankedCauses,
        DetailedDiagnosisFinalResult finalResult
) {
}
