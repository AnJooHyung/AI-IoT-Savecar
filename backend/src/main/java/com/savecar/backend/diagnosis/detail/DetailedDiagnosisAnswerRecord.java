package com.savecar.backend.diagnosis.detail;

import java.time.Instant;

public record DetailedDiagnosisAnswerRecord(
        String questionId,
        DetailedDiagnosisAnswerChoice answer,
        Instant answeredAt
) {
}
