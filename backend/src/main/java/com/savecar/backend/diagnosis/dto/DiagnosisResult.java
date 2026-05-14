package com.savecar.backend.diagnosis.dto;

import com.savecar.backend.common.VehicleStatus;
import java.time.Instant;
import java.util.List;

public record DiagnosisResult(
        String vehicleId,
        Instant timestamp,
        VehicleStatus status,
        Double anomalyScore,
        Double thresholdExcess,
        List<CauseCandidate> causeCandidates,
        Double confidence,
        List<EvidenceItem> evidence
) {

    public static DiagnosisResult skeleton(String vehicleId) {
        return new DiagnosisResult(
                vehicleId,
                Instant.now(),
                VehicleStatus.NORMAL,
                null,
                null,
                List.of(),
                null,
                List.of()
        );
    }
}
