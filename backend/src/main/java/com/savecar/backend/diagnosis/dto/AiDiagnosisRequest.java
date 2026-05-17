package com.savecar.backend.diagnosis.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AiDiagnosisRequest(
        String vehicleId,
        OffsetDateTime timestamp,
        String source,
        String scenarioId,
        boolean scenarioActive,
        int snapshotWindowSec,
        int sampleIntervalSec,
        List<AiDiagnosisSample> samples
) {
}
