package com.savecar.backend.diagnosis.dto;

/**
 * AI Server가 배기 이상 여부를 판단할 때 보는 배기 계열 특징값 묶음이다.
 */
public record AiExhaustEcu(
        Double egrCommanded,
        Double egrError,
        Double exhaustPressureBank1,
        Double dpfBank1DeltaPressure,
        Double dpfBank1InletTemp
) {
}
