package com.savecar.backend.diagnosis.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * simulator snapshot을 AI Server 요청 형식으로 재구성한 내부 계약이다.
 */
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
