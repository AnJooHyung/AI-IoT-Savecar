package com.savecar.backend.gpt.dto;

import java.util.List;

public record DetailedDiagnosisGptStartResponse(
        List<DetailedDiagnosisGptQuestion> questions
) {
}
