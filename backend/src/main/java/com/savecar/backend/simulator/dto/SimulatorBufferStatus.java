package com.savecar.backend.simulator.dto;

/**
 * simulator 내부 10초 샘플 버퍼 상태 조회 응답이다.
 */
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
