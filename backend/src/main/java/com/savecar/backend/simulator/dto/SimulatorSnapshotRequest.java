package com.savecar.backend.simulator.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.List;

public record SimulatorSnapshotRequest(
        @NotBlank String vehicleId,
        @NotNull OffsetDateTime timestamp,
        @NotBlank String source,
        @NotBlank String scenarioId,
        @NotBlank String scenarioLabel,
        boolean scenarioActive,
        @Min(1) int snapshotWindowSec,
        @Min(1) int sampleIntervalSec,
        @Valid @NotEmpty List<SimulatorSnapshotSample> samples
) {
}
