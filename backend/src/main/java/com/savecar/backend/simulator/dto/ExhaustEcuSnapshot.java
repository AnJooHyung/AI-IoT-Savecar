package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotNull;

public record ExhaustEcuSnapshot(
        @NotNull Double egrCommanded,
        @NotNull Double egrError,
        @NotNull Double exhaustPressureBank1,
        @NotNull Double dpfBank1DeltaPressure,
        @NotNull Double dpfBank1InletTemp
) {
}
