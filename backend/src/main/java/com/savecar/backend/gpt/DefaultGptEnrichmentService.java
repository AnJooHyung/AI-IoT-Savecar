package com.savecar.backend.gpt;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.client.GptClient;
import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.simulator.dto.EcuWindow;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class DefaultGptEnrichmentService implements GptEnrichmentService {

    private final GptClient gptClient;

    public DefaultGptEnrichmentService(GptClient gptClient) {
        this.gptClient = gptClient;
    }

    @Override
    public Optional<WatchGuidance> enrichIfWatch(DiagnosisResult diagnosisResult, EcuWindow ecuWindow) {
        if (diagnosisResult.status() != VehicleStatus.WATCH) {
            return Optional.empty();
        }

        return Optional.of(
                gptClient.requestWatchGuidance(new GptGuidanceRequest(ecuWindow, diagnosisResult))
        );
    }
}
