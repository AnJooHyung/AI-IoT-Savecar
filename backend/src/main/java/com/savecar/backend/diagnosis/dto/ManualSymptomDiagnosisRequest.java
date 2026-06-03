package com.savecar.backend.diagnosis.dto;

import jakarta.validation.constraints.NotBlank;

public record ManualSymptomDiagnosisRequest(
        String vehicleId,
        @NotBlank String userSymptom
) {
}
