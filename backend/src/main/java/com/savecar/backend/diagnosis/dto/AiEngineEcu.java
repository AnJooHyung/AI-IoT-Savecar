package com.savecar.backend.diagnosis.dto;

/**
 * AI Server에 전달할 엔진 ECU 특징값 묶음이다.
 */
public record AiEngineEcu(
        Double engineLoad,
        Double coolantTemp,
        Double fuelFlowRate
) {
}
