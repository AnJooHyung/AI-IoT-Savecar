package com.savecar.backend.websocket;

/**
 * 호환용 diagnosis 결과에 포함되는 근거값 1건이다.
 */
public record BackendEvidenceItemMessage(
        String signalName,
        Double observedValue,
        Double baselineValue,
        Double deviation
) {
}
