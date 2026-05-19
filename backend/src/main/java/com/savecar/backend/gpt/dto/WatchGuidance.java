package com.savecar.backend.gpt.dto;

import java.util.List;

/**
 * frontend에 전달할 구조화된 WATCH 후속 가이드 모델이다.
 */
public record WatchGuidance(
        List<String> checklist,
        String driverExplanation,
        List<String> recommendedActions,
        String estimatedCost,
        String finalSummary
) {
}
