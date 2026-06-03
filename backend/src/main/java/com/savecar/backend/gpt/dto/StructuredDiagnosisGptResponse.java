package com.savecar.backend.gpt.dto;

import java.util.List;

public record StructuredDiagnosisGptResponse(
        String diagnosisType,
        String status,
        String userSymptom,
        String summary,
        List<GptRankedCause> rankedCauses,
        List<String> actionGuide,
        Boolean needRepairShop,
        String disclaimer
) {
}
