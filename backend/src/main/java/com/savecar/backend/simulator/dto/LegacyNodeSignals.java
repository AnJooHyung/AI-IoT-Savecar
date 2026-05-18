package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotNull;

public record LegacyNodeSignals(
        @NotNull Double engineRpm,
        @NotNull Double speedObd,
        @NotNull Double throttlePosition,
        @NotNull Double acceleratorPedalPositionD,
        @NotNull Double throttle,
        @NotNull Double brake
) {
}
