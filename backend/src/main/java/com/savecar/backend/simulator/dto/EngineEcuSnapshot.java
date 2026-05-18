package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotNull;

public record EngineEcuSnapshot(
        @NotNull Double engineLoad,
        @NotNull Double coolantTemp,
        @NotNull Double fuelFlowRate
) {
}
