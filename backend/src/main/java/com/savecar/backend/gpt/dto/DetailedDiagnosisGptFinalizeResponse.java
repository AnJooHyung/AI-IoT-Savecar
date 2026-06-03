package com.savecar.backend.gpt.dto;

import java.util.List;

public record DetailedDiagnosisGptFinalizeResponse(
        String finalSummary,
        String driverExplanation,
        List<String> recommendedActions,
        String estimatedCost
) {
}
