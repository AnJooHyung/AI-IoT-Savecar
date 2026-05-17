package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SimulatorLatestControl(
        @NotBlank String vehicleId,
        @NotBlank @Pattern(regexp = "P|R|N|D") String gear,
        @NotBlank String scenarioId,
        @NotBlank String scenarioLabel,
        boolean scenarioActive,
        @Min(0) @Max(100) int throttle,
        @Min(0) @Max(100) int brake
) {
}
