package com.savecar.backend.gpt;

import com.savecar.backend.gpt.client.DetailedDiagnosisGptClient;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeResponse;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartResponse;
import org.springframework.stereotype.Service;

@Service
public class DefaultDetailedDiagnosisGptService implements DetailedDiagnosisGptService {

    private final DetailedDiagnosisGptClient detailedDiagnosisGptClient;

    public DefaultDetailedDiagnosisGptService(DetailedDiagnosisGptClient detailedDiagnosisGptClient) {
        this.detailedDiagnosisGptClient = detailedDiagnosisGptClient;
    }

    @Override
    public DetailedDiagnosisGptStartResponse startSession(DetailedDiagnosisGptStartRequest request) {
        return detailedDiagnosisGptClient.startSession(request);
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        return detailedDiagnosisGptClient.finalizeSession(request);
    }
}
