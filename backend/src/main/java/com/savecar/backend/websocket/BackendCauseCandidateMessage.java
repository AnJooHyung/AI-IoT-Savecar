package com.savecar.backend.websocket;

public record BackendCauseCandidateMessage(
        String code,
        String label,
        Double confidence
) {
}
