package com.savecar.backend.websocket;

/**
 * WATCH 이후 생성된 가이드를 호환용 websocket 메시지로 감싼 형태다.
 */
import java.util.List;

public record BackendWatchGuidanceMessage(
        List<String> checklist,
        String driverExplanation,
        List<String> recommendedActions,
        String estimatedCost,
        String finalSummary
) {
}
