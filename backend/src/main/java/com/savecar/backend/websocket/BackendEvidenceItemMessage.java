package com.savecar.backend.websocket;

public record BackendEvidenceItemMessage(
        String signalName,
        Double observedValue,
        Double baselineValue,
        Double deviation
) {
}
