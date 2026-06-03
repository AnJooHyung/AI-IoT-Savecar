package com.savecar.backend.diagnosis.dto;

import java.util.List;

/**
 * 진단 결과에서 제시하는 원인 후보 1건이다.
 */
public record CauseCandidate(
        String code,
        String label,
        Double score,
        Integer rank,
        Integer priorityScore,
        Integer severityScore,
        Integer suspicionScore,
        String reason,
        List<String> evidence,
        List<String> checkItems
) {

    public CauseCandidate(String code, String label, Double score) {
        this(code, label, score, null, null, null, null, null, List.of(), List.of());
    }
}
