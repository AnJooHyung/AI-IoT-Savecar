package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Raw signals that exist in final_dataset.csv and are the primary diagnosis input.
 */
public record EcuWindowRawSignals(
        @NotNull Double engineRpm,
        @NotNull Double speedObd,
        @NotNull Double engineLoad,
        @NotNull Double engineCoolantTemperature,
        @NotNull Double intakeAirTemperature,
        @NotNull Double fuelFlowRatePerHour,
        @NotNull Double throttlePosition,
        @NotNull Double intakeManifoldPressure
) {
}
