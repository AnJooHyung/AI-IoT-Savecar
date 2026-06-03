package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.AutoDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.ManualDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;

public interface StructuredDiagnosisGptClient {

    StructuredDiagnosisGptResponse createAutoDiagnosis(AutoDiagnosisGptRequest request);

    StructuredDiagnosisGptResponse createManualDiagnosis(ManualDiagnosisGptRequest request);
}
