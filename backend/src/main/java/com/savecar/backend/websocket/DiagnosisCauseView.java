package com.savecar.backend.websocket;

import java.util.List;

/**
 * dashboard 진단 카드의 원인 후보 1건 view-model이다.
 */
public record DiagnosisCauseView(
        String id,
        String name,
        Integer score,
        Integer rank,
        Integer priorityScore,
        Integer severityScore,
        Integer suspicionScore,
        String reason,
        List<String> evidence,
        List<String> checkItems
) {

    public DiagnosisCauseView(String id, String name, Integer score) {
        this(id, name, score, null, null, null, null, null, List.of(), List.of());
    }
}
