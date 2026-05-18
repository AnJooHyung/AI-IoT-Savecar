package com.savecar.backend.websocket;

import java.util.List;

public record BackendWatchGuidanceMessage(
        List<String> checklist,
        String driverExplanation,
        List<String> recommendedActions,
        String estimatedCost,
        String finalSummary
) {
}
