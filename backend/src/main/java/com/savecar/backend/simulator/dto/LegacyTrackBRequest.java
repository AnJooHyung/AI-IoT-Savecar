package com.savecar.backend.simulator.dto;

/**
 * 현재 simulator가 10초 자동 진단 때 backend로 보내는 기본 Track B payload다.
 */
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record LegacyTrackBRequest(
        @NotBlank String vehicleId,
        @NotNull OffsetDateTime windowStart,
        @NotNull OffsetDateTime windowEnd,
        @NotNull @Valid LegacyEcuSignals ecuSignals,
        @NotNull @Valid LegacyNodeSignals nodeSignals,
        @NotBlank String scenarioTag
) {
}
