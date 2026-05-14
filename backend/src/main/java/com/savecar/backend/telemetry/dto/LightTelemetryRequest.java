package com.savecar.backend.telemetry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record LightTelemetryRequest(
        @NotBlank String vehicleId,
        @NotNull Integer speedKmh,
        @NotNull Integer rpm,
        @NotBlank @Pattern(regexp = "P|R|N|D") String gear
) {
}
