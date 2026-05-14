package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.NotBlank;

public record ManualDiagnosisRequest(
        @NotBlank String vehicleId,
        String requestedBy,
        String reason
) {
}
