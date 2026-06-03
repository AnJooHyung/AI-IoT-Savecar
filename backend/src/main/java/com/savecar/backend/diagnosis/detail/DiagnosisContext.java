package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record DiagnosisContext(
        String diagnosisId,
        String vehicleId,
        Instant timestamp,
        VehicleStatus status,
        List<String> problemFeatures,
        Map<String, Double> featureErrors,
        Map<String, Double> featureThresholds,
        Map<String, Double> initialEcuScores,
        Map<String, Double> initialScenarioScores,
        List<CauseCandidate> rankedCauses,
        List<EvidenceItem> evidence,
        List<Map<String, Double>> modelFeaturesWindow
) {
}
