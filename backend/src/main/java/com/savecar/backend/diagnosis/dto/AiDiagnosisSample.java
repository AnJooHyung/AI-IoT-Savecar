package com.savecar.backend.diagnosis.dto;

import java.util.Map;

/**
 * One sample inside a 10-second diagnosis window.
 */
public record AiDiagnosisSample(
        int offsetSec,
        AiDrivingState driving,
        Map<String, Double> modelFeatures
) {
}
