package com.savecar.backend.websocket;

/**
 * dashboard 진단 카드의 원인 후보 1건 view-model이다.
 */
public record DiagnosisCauseView(
        String id,
        String name,
        Integer probability
) {
}
