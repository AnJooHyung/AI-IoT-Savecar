package com.savecar.backend.diagnosis.client;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.simulator.dto.EcuWindow;

public interface DiagnosisClient {

    DiagnosisResult requestDiagnosis(EcuWindow window);
}
