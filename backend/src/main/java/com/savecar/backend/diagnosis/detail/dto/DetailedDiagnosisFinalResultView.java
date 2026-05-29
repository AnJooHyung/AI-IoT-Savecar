package com.savecar.backend.diagnosis.detail.dto;

import java.util.List;

public record DetailedDiagnosisFinalResultView(
        String finalScenario,
        String finalScenarioLabel,
        String finalSummary,
        String driverExplanation,
        List<String> recommendedActions,
        String estimatedCost
) {
}
