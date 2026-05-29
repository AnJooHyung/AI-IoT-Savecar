package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import java.util.List;

public record DetailedDiagnosisGptFinalizeRequest(
        String diagnosisId,
        String vehicleId,
        List<DetailedDiagnosisCandidateView> ecuCandidates,
        List<DetailedDiagnosisCandidateView> scenarioCandidates,
        List<DetailedDiagnosisGptAnswerSummary> answers
) {
}
