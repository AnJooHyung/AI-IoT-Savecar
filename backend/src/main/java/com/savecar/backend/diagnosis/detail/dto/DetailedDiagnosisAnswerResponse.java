package com.savecar.backend.diagnosis.detail.dto;

import java.util.List;

public record DetailedDiagnosisAnswerResponse(
        boolean completed,
        String sessionId,
        String diagnosisId,
        boolean reviewed,
        String primaryScenarioCode,
        String primaryScenarioLabel,
        List<DetailedDiagnosisCandidateView> ecuCandidates,
        List<DetailedDiagnosisCandidateView> scenarioCandidates,
        List<DetailedDiagnosisQuestionView> questions,
        DetailedDiagnosisQuestionView nextQuestion,
        int questionIndex,
        int questionCount,
        DetailedDiagnosisFinalResultView finalResult
) {
}
