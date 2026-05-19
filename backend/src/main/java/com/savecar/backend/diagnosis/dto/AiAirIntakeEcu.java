package com.savecar.backend.diagnosis.dto;

/**
 * AI Server에 전달할 흡기 계열 특징값 묶음이다.
 */
public record AiAirIntakeEcu(
        Double maf,
        Double intakeAirTemp,
        Double intakeManifoldPressure
) {
}
