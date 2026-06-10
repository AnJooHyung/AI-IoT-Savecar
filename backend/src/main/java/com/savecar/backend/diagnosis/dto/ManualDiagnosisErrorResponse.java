package com.savecar.backend.diagnosis.dto;

public record ManualDiagnosisErrorResponse(
        String code,
        String message,
        boolean retryable
) {
}
