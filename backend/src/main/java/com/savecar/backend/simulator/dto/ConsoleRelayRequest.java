package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotBlank;

public record ConsoleRelayRequest(
        @NotBlank String vehicleId,
        @NotBlank String commandType,
        Double throttle,
        Double brake,
        String gear,
        String scenarioAction
) {
}
