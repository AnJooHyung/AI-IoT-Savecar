package com.savecar.backend.websocket;

/**
 * dashboard에 노출할 진단 근거 1건 view-model이다.
 */
public record DiagnosisEvidenceView(
        String id,
        String label,
        String value,
        String normalRange,
        String reason
) {
}
