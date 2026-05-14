package com.savecar.backend.diagnosis.client;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.simulator.dto.EcuWindow;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class WebClientDiagnosisClient implements DiagnosisClient {

    private final WebClient diagnosisWebClient;

    public WebClientDiagnosisClient(@Qualifier("diagnosisWebClient") WebClient diagnosisWebClient) {
        this.diagnosisWebClient = diagnosisWebClient;
    }

    @Override
    public DiagnosisResult requestDiagnosis(EcuWindow window) {
        throw new UnsupportedOperationException("AI diagnosis client skeleton is not implemented yet.");
    }
}
