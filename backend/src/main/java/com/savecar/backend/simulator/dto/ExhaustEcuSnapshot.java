package com.savecar.backend.simulator.dto;

/**
 * simulator snapshot 안의 배기 ECU 원본 데이터 묶음이다.
 */
import jakarta.validation.constraints.NotNull;

public record ExhaustEcuSnapshot(
        @NotNull Double egrCommanded,
        @NotNull Double egrError,
        @NotNull Double exhaustPressureBank1,
        @NotNull Double dpfBank1DeltaPressure,
        @NotNull Double dpfBank1InletTemp
) {
}
