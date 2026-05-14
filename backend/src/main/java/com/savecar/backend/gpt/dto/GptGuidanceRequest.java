package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.simulator.dto.EcuWindow;

public record GptGuidanceRequest(
        EcuWindow ecuWindow,
        DiagnosisResult diagnosisResult
) {
}
