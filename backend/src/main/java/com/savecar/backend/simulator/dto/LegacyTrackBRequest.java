package com.savecar.backend.simulator.dto;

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
