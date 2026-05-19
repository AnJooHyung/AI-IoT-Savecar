package com.savecar.backend.diagnosis.dto;

/**
 * 진단 결과가 제시한 원인 후보 1건이다.
 */
public record CauseCandidate(
        String code,
        String label,
        Double confidence
) {
}
