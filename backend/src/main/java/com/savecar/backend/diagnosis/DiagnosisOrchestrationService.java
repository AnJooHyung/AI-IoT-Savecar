package com.savecar.backend.diagnosis;

import com.savecar.backend.simulator.dto.EcuWindow;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;

public interface DiagnosisOrchestrationService {

    void handleAutomaticWindow(EcuWindow window);

    void requestManualDiagnosis(ManualDiagnosisRequest request);
}
