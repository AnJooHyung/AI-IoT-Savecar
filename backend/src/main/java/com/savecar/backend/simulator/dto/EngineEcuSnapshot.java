package com.savecar.backend.simulator.dto;

/**
 * simulator snapshot 안의 엔진 ECU 원본 데이터 묶음이다.
 */
import jakarta.validation.constraints.NotNull;

public record EngineEcuSnapshot(
        @NotNull Double engineLoad,
        @NotNull Double coolantTemp,
        @NotNull Double fuelFlowRate
) {
}
