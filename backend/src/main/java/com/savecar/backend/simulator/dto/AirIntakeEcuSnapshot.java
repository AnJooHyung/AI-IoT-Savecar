package com.savecar.backend.simulator.dto;

/**
 * simulator snapshot 안의 흡기 ECU 원본 데이터 묶음이다.
 */
import jakarta.validation.constraints.NotNull;

public record AirIntakeEcuSnapshot(
        @NotNull Double maf,
        @NotNull Double intakeAirTemp,
        @NotNull Double intakeManifoldPressure
) {
}
