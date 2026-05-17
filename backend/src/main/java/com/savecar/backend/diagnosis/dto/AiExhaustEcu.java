package com.savecar.backend.diagnosis.dto;

public record AiExhaustEcu(
        Double egrCommanded,
        Double egrError,
        Double exhaustPressureBank1,
        Double dpfBank1DeltaPressure,
        Double dpfBank1InletTemp
) {
}
