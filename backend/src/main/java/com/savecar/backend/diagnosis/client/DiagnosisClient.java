package com.savecar.backend.diagnosis.client;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;

public interface DiagnosisClient {

    DiagnosisResult requestDiagnosis(AiDiagnosisRequest request);
}
