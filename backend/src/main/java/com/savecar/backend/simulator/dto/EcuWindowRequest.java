package com.savecar.backend.simulator.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Primary Track B diagnosis contract: 10 one-second samples plus metadata.
 */
public record EcuWindowRequest(
        @NotBlank String vehicleId,
        @NotBlank String windowId,
        @NotNull OffsetDateTime windowStart,
        @NotNull OffsetDateTime windowEnd,
        @Min(1) int sampleIntervalSec,
        @NotBlank String scenarioTag,
        @NotBlank String faultScenarioId,
        @NotNull List<String> symptoms,
        @Valid @NotEmpty List<EcuWindowSample> samples
) {
}
