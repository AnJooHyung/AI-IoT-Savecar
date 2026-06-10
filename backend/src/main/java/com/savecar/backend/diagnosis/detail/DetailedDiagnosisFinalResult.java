package com.savecar.backend.diagnosis.detail;

import java.util.List;

public record DetailedDiagnosisFinalResult(
        String finalScenario,
        String finalScenarioLabel,
        String finalSummary,
        String driverExplanation,
        List<String> recommendedActions,
        String estimatedCost
) {
}
