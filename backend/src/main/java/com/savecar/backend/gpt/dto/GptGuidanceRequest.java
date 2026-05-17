package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;

public record GptGuidanceRequest(
        AiDiagnosisRequest aiDiagnosisRequest,
        DiagnosisResult diagnosisResult
) {
}
