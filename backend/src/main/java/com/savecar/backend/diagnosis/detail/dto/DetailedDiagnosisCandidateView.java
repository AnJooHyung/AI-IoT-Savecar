package com.savecar.backend.diagnosis.detail.dto;

import java.util.List;

public record DetailedDiagnosisCandidateView(
        String code,
        String label,
        double probability,
        double score,
        Integer rank,
        Integer priorityScore,
        Integer severityScore,
        Integer suspicionScore,
        String reason,
        List<String> checkItems
) {

    public DetailedDiagnosisCandidateView(String code, String label, double probability, double score) {
        this(code, label, probability, score, null, null, null, null, null, List.of());
    }
}
