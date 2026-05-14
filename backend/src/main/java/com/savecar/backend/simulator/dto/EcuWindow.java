package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Map;

public record EcuWindow(
        @NotBlank String vehicleId,
        @NotNull Instant windowStart,
        @NotNull Instant windowEnd,
        Map<String, Double> ecuSignals,
        Map<String, Double> nodeSignals,
        String scenarioTag
) {
}
