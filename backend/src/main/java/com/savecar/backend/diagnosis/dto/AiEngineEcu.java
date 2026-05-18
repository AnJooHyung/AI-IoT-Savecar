package com.savecar.backend.diagnosis.dto;

public record AiEngineEcu(
        Double engineLoad,
        Double coolantTemp,
        Double fuelFlowRate
) {
}
