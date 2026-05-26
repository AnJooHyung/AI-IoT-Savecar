package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Derived simulator-only helper signals used for evidence and small tie-breaks.
 */
public record EcuWindowDerivedSignals(
        @NotNull Double egrCommanded,
        @NotNull Double egrError,
        @NotNull Double exhaustPressureBank1,
        @NotNull Double dpfBank1DeltaPressure,
        @NotNull Double dpfBank1InletTemperature,
        @NotNull Double massAirFlowRate,
        @NotNull Double acceleratorPedalPositionD
) {
}
