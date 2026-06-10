package com.savecar.backend.diagnosis.detail.dto;

import java.util.List;

public record DetailedDiagnosisSessionResponse(
        String sessionId,
        String diagnosisId,
        boolean completed,
        boolean reviewed,
        String primaryScenarioCode,
        String primaryScenarioLabel,
        List<DetailedDiagnosisCandidateView> ecuCandidates,
        List<DetailedDiagnosisCandidateView> scenarioCandidates,
        List<DetailedDiagnosisQuestionView> questions,
        DetailedDiagnosisQuestionView currentQuestion,
        int questionIndex,
        int questionCount,
        DetailedDiagnosisFinalResultView finalResult
) {
}
