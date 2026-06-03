package com.savecar.backend.gpt;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;

public interface GptDiagnosisService {

    StructuredDiagnosisGptResponse createAutoDiagnosis(AiDiagnosisRequest request, DiagnosisEvaluation evaluation);

    StructuredDiagnosisGptResponse createManualDiagnosis(String vehicleId, String userSymptom);
}
