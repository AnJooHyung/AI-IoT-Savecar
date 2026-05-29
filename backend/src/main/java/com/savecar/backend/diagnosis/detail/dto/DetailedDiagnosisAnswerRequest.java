package com.savecar.backend.diagnosis.detail.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DetailedDiagnosisAnswerRequest(
        @NotBlank String sessionId,
        @NotBlank String questionId,
        @NotBlank
        @Pattern(regexp = "YES|NO|UNKNOWN")
        String answer
) {
}
