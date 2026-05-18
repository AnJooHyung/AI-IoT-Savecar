package com.savecar.backend.websocket;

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
