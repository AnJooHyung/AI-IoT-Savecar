package com.savecar.backend.diagnosis.dto;

public record AiDrivingState(
        Double km,
        Integer speed,
        Integer rpm,
        String gear
) {
}
