package com.savecar.backend.simulator.dto;

/**
 * legacy Track B payload의 주행 노드 정보 영역이다.
 */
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
