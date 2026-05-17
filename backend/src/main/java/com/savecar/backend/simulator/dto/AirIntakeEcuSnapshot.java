package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotNull;

public record AirIntakeEcuSnapshot(
        @NotNull Double maf,
        @NotNull Double intakeAirTemp,
        @NotNull Double intakeManifoldPressure
) {
}
