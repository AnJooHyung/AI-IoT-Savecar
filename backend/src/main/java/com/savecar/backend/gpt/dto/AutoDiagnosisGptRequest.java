package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.dto.EvidenceItem;
import java.util.List;
import java.util.Map;

public record AutoDiagnosisGptRequest(
        String vehicleId,
        List<String> allowedCauses,
        List<String> problemFeatures,
        Map<String, Double> featureErrors,
        Map<String, Double> featureThresholds,
        List<EvidenceItem> evidence
) {
}
