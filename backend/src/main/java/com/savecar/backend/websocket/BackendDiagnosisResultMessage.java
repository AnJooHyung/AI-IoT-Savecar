package com.savecar.backend.websocket;

/**
 * backend 호환용 diagnosis 결과 메시지다.
 */
import com.savecar.backend.common.VehicleStatus;
import java.time.Instant;
import java.util.List;

public record BackendDiagnosisResultMessage(
        String vehicleId,
        Instant timestamp,
        VehicleStatus status,
        Double anomalyScore,
        Double thresholdExcess,
        List<BackendCauseCandidateMessage> causeCandidates,
        Double confidence,
        List<BackendEvidenceItemMessage> evidence
) {
}
