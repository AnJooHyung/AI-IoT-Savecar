package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import java.util.List;

public record DetailedDiagnosisGptFinalizeRequest(
        String diagnosisId,
        String vehicleId,
        String primaryScenarioCode,
        String primaryScenarioLabel,
        List<CauseCandidate> rankedCauses,
        List<DetailedDiagnosisCandidateView> sensorCandidates,
        List<DetailedDiagnosisGptAnswerSummary> answers,
        List<String> scenarioSpecificSignals,
        boolean doNotMixScenarioGuidance
) {
}
