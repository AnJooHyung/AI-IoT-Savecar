package com.savecar.backend.diagnosis.dto;

public record AiDiagnosisSample(
        int offsetSec,
        AiDrivingState driving,
        AiEngineEcu engineEcu,
        AiAirIntakeEcu airIntakeEcu,
        AiExhaustEcu exhaustEcu
) {
}
