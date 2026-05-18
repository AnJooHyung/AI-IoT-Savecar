package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotNull;

public record LegacyEcuSignals(
        @NotNull Double engineLoad,
        @NotNull Double engineCoolantTemperature,
        @NotNull Double intakeAirTemperature,
        @NotNull Double fuelFlowRatePerHour,
        @NotNull Double massAirFlowRate,
        @NotNull Double egrCommanded,
        @NotNull Double egrError,
        @NotNull Double exhaustPressureBank1,
        @NotNull Double dpfBank1DeltaPressure,
        @NotNull Double dpfBank1InletTemperature,
        @NotNull Double intakeManifoldPressure
) {
}
