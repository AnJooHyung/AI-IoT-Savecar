package com.savecar.backend.websocket;

public record DiagnosisCauseView(
        String id,
        String name,
        Integer probability
) {
}
