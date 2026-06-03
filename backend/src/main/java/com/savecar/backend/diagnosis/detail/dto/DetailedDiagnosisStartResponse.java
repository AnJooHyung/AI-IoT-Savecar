package com.savecar.backend.diagnosis.detail.dto;

import java.util.List;

public record DetailedDiagnosisStartResponse(
        String sessionId,
        String diagnosisId,
        boolean reviewed,
        List<DetailedDiagnosisCandidateView> ecuCandidates,
        List<DetailedDiagnosisCandidateView> scenarioCandidates,
        List<DetailedDiagnosisQuestionView> questions,
        DetailedDiagnosisQuestionView currentQuestion,
        int questionIndex,
        int questionCount
) {
}
