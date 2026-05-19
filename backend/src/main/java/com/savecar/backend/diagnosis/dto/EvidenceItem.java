package com.savecar.backend.diagnosis.dto;

/**
 * 진단 결과를 뒷받침하는 근거값 1건이다.
 */
public record EvidenceItem(
        String signalName,
        Double observedValue,
        Double baselineValue,
        Double deviation
) {
}
