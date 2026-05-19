package com.savecar.backend.simulator.dto;

/**
 * 최신 snapshot 안의 개별 1초 샘플 1건이다.
 */
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SimulatorSnapshotSample(
        @Min(0) int offsetSec,
        @Valid @NotNull SimulatorDrivingState driving,
        @Valid @NotNull SimulatorEcuGroups ecuGroups
) {
}
