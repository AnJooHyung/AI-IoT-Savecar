package com.savecar.backend.gpt.dto;

public record ManualDiagnosisGptRequest(
        String vehicleId,
        String userSymptom
) {
}
