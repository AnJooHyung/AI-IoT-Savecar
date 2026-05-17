package com.savecar.backend.websocket;

public record DiagnosisEvidenceView(
        String id,
        String label,
        String value,
        String normalRange,
        String reason
) {
}
