package com.savecar.backend.diagnosis.client;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;

/**
 * AI 진단 엔진 호출을 추상화한 client 인터페이스다.
 */
public interface DiagnosisClient {

    DiagnosisEvaluation evaluateDiagnosis(AiDiagnosisRequest request);

    default DiagnosisResult requestDiagnosis(AiDiagnosisRequest request) {
        return evaluateDiagnosis(request).diagnosisResult();
    }
}
