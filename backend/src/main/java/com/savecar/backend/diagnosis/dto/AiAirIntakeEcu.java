package com.savecar.backend.diagnosis.dto;

public record AiAirIntakeEcu(
        Double maf,
        Double intakeAirTemp,
        Double intakeManifoldPressure
) {
}
