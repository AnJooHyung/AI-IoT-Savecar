package com.savecar.backend.simulator.dto;

/**
 * 최신 snapshot 형식에서 ECU 데이터를 기능 영역별로 묶은 컨테이너다.
 */
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record SimulatorEcuGroups(
        @Valid @NotNull EngineEcuSnapshot engineEcu,
        @Valid @NotNull AirIntakeEcuSnapshot airIntakeEcu,
        @Valid @NotNull ExhaustEcuSnapshot exhaustEcu
) {
}
