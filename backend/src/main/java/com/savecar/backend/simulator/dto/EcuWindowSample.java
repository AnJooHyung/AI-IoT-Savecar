package com.savecar.backend.simulator.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * One second sample inside a 10-second Track B window.
 */
public record EcuWindowSample(
        @NotNull OffsetDateTime timestamp,
        @NotNull @Valid EcuWindowRawSignals rawSignals,
        @NotNull @Valid EcuWindowDerivedSignals derivedSignals,
        @NotNull Map<String, Double> aiFeatures,
        @NotNull @Valid EcuWindowControlSnapshot control
) {
}
