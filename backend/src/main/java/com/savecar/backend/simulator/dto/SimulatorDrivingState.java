package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SimulatorDrivingState(
        @NotNull Double km,
        @NotNull Integer speed,
        @NotNull Integer rpm,
        @NotBlank @Pattern(regexp = "P|R|N|D") String gear
) {
}
