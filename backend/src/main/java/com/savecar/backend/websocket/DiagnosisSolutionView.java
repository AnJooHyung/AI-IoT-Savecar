package com.savecar.backend.websocket;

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
