package com.savecar.backend.diagnosis.detail.dto;

import java.util.List;

public record DetailedDiagnosisQuestionView(
        String id,
        String text,
        List<String> choices
) {
}
