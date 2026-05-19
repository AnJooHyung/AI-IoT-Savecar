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
/**
 * 진단 결과가 WATCH일 때만 GPT 또는 stub guidance를 붙이는 기본 구현이다.
 */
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
    /**
     * NORMAL이면 가이드를 만들지 않고, WATCH이면 현재 mode에 맞는 guidance를 생성한다.
     */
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
