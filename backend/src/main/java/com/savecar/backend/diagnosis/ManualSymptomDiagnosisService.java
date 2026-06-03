package com.savecar.backend.diagnosis;

import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisResponse;

public interface ManualSymptomDiagnosisService {

    ManualSymptomDiagnosisResponse diagnose(ManualSymptomDiagnosisRequest request);
}
