package com.savecar.backend.diagnosis.dto;

import java.util.List;

public record ManualSymptomDiagnosisResponse(
        String diagnosisType,
        String status,
        String userSymptom,
        String summary,
        List<CauseCandidate> rankedCauses,
        List<String> actionGuide,
        boolean needRepairShop,
        String disclaimer
) {
}
