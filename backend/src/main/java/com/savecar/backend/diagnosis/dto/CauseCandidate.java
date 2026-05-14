package com.savecar.backend.diagnosis.dto;

public record CauseCandidate(
        String code,
        String label,
        Double confidence
) {
}
