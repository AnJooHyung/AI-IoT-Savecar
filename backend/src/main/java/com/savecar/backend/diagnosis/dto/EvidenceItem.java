package com.savecar.backend.diagnosis.dto;

public record EvidenceItem(
        String signalName,
        Double observedValue,
        Double baselineValue,
        Double deviation
) {
}
