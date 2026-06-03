package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import java.util.List;

public record DetailedDiagnosisGptStartRequest(
        String diagnosisId,
        String vehicleId,
        String summary,
        List<CauseCandidate> rankedCauses,
        List<DetailedDiagnosisCandidateView> sensorCandidates
) {
}
