package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import java.util.List;

public record DetailedDiagnosisGptStartRequest(
        String diagnosisId,
        String vehicleId,
        List<DetailedDiagnosisCandidateView> ecuCandidates,
        List<DetailedDiagnosisCandidateView> scenarioCandidates
) {
}
