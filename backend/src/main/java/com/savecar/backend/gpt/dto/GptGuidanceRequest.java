package com.savecar.backend.gpt.dto;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;

/**
 * GPT 가이드 생성을 위해 진단 결과와 진단 요청 맥락을 함께 묶은 내부 요청 모델이다.
 */
public record GptGuidanceRequest(
        AiDiagnosisRequest aiDiagnosisRequest,
        DiagnosisResult diagnosisResult
) {
}
