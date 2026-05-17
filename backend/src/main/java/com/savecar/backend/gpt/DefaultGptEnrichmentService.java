package com.savecar.backend.gpt;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.client.GptClient;
import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class DefaultGptEnrichmentService implements GptEnrichmentService {

    private final GptClient gptClient;
    private final String gptMode;

    public DefaultGptEnrichmentService(
            GptClient gptClient,
            @Value("${savecar.gpt.mode:stub}") String gptMode
    ) {
        this.gptClient = gptClient;
        this.gptMode = gptMode;
    }

    @Override
    public Optional<WatchGuidance> enrichIfWatch(DiagnosisResult diagnosisResult, AiDiagnosisRequest aiDiagnosisRequest) {
        if (diagnosisResult.status() != VehicleStatus.WATCH) {
            return Optional.empty();
        }
        if ("disabled".equalsIgnoreCase(gptMode)) {
            return Optional.empty();
        }

        return Optional.of(
                gptClient.requestWatchGuidance(new GptGuidanceRequest(aiDiagnosisRequest, diagnosisResult))
        );
    }
}
