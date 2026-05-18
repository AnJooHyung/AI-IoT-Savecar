package com.savecar.backend.simulator.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record SimulatorEcuGroups(
        @Valid @NotNull EngineEcuSnapshot engineEcu,
        @Valid @NotNull AirIntakeEcuSnapshot airIntakeEcu,
        @Valid @NotNull ExhaustEcuSnapshot exhaustEcu
) {
}
