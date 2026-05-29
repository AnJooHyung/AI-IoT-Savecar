package com.savecar.backend.diagnosis.client;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
@ConditionalOnProperty(name = "savecar.diagnosis.mode", havingValue = "remote")
/**
 * 실제 AI server 연동 시 사용될 remote diagnosis client skeleton이다.
 */
public class WebClientDiagnosisClient implements DiagnosisClient {

    private final WebClient diagnosisWebClient;

    public WebClientDiagnosisClient(@Qualifier("diagnosisWebClient") WebClient diagnosisWebClient) {
        this.diagnosisWebClient = diagnosisWebClient;
    }

    @Override
    public DiagnosisEvaluation evaluateDiagnosis(AiDiagnosisRequest request) {
        throw new UnsupportedOperationException("AI diagnosis client skeleton is not implemented yet.");
    }
}
