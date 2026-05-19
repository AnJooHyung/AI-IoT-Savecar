package com.savecar.backend.websocket;

/**
 * 과거 호환용 diagnosis websocket 메시지에서 원인 후보 1건을 표현한다.
 */
public record BackendCauseCandidateMessage(
        String code,
        String label,
        Double confidence
) {
}
