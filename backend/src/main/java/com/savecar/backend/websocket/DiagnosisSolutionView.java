package com.savecar.backend.websocket;

/**
 * dashboard의 조치 가이드 블록 전체를 표현하는 view-model이다.
 */
import java.util.List;

public record DiagnosisSolutionView(
        String primaryCause,
        Integer probability,
        String drivingAdvice,
        String maintenanceAdvice,
        String recommendedInspection,
        String estimatedCost,
        List<String> evidenceTags
) {
}
