package com.savecar.backend.gpt.dto;

import java.util.List;

public record GptRankedCause(
        Integer rank,
        String cause,
        Integer priorityScore,
        Integer severityScore,
        Integer suspicionScore,
        String reason,
        List<String> evidence,
        List<String> checkItems
) {
}
