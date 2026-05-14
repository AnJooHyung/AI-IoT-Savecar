package com.savecar.backend.gpt.dto;

import java.util.List;

public record WatchGuidance(
        List<String> checklist,
        String driverExplanation,
        List<String> recommendedActions,
        String estimatedCost,
        String finalSummary
) {
}
