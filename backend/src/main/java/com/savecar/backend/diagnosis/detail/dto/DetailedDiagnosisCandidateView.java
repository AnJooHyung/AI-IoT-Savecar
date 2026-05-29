package com.savecar.backend.diagnosis.detail.dto;

public record DetailedDiagnosisCandidateView(
        String code,
        String label,
        double probability
) {
}
