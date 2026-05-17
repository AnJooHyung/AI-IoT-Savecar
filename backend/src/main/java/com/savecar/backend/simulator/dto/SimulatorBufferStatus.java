package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record SimulatorBufferStatus(
        boolean active,
        @NotBlank String vehicleId,
        @NotBlank String scenarioId,
        boolean scenarioActive,
        @Min(0) int sampleCount,
        @Min(1) int snapshotWindowSec,
        @Min(1) int sampleIntervalSec,
        @NotBlank String backendUrl,
        String lastSnapshotSentAt,
        Integer lastSendStatus,
        String lastSendError
) {
}
