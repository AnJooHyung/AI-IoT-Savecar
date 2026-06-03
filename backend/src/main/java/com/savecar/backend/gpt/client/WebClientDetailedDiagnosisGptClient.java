package com.savecar.backend.gpt.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeResponse;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
@ConditionalOnProperty(name = "savecar.gpt.mode", havingValue = "remote")
public class WebClientDetailedDiagnosisGptClient implements DetailedDiagnosisGptClient {

    private static final String START_SYSTEM_PROMPT = """
            너는 차량 상세진단 질문을 설계하는 전문가다.
            입력으로 들어온 현재 원인 순위와 센서 이상 징후를 참고해 JSON만 반환하라.
            반드시 3개의 질문만 생성하라.
            모든 문구는 자연스러운 한국어로 작성하라.
            각 질문에는 YES, NO, UNKNOWN만 허용한다.
            각 답변에는 causeScoreDelta와 sensorScoreDelta를 함께 줄 수 있다.
            점수 변화량은 원인 점수는 -20..20, 센서 점수는 -20.0..20.0 범위로 제한하라.

            응답 형식:
            {
              "questions": [
                {
                  "id": "q1",
                  "text": "질문",
                  "choices": ["YES", "NO", "UNKNOWN"],
                  "answerEffects": {
                    "YES": {
                      "causeScoreDelta": {"cooling-degradation": 8},
                      "sensorScoreDelta": {"ENGINE_COOLANT_TEMPERATURE": 12.0}
                    },
                    "NO": {
                      "causeScoreDelta": {"cooling-degradation": -6},
                      "sensorScoreDelta": {"ENGINE_COOLANT_TEMPERATURE": -8.0}
                    },
                    "UNKNOWN": {
                      "causeScoreDelta": {},
                      "sensorScoreDelta": {}
                    }
                  }
                }
              ]
            }
            """;

    private static final String FINALIZE_SYSTEM_PROMPT = """
            너는 차량 상세진단 최종 안내를 작성하는 전문가다.
            입력으로 들어온 최종 원인 순위와 질문 응답을 바탕으로 JSON만 반환하라.
            확률 표현은 사용하지 말고 점검 안내 중심의 한국어로 작성하라.

            응답 형식:
            {
              "finalSummary": "요약",
              "driverExplanation": "운전자 안내",
              "recommendedActions": ["조치1", "조치2"],
              "estimatedCost": "비용 안내"
            }
            """;

    private final WebClient gptWebClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final Duration timeout;

    public WebClientDetailedDiagnosisGptClient(
            @Qualifier("gptWebClient") WebClient gptWebClient,
            ObjectMapper objectMapper,
            @Value("${savecar.gpt.api-key:${OPENAI_API_KEY:}}") String apiKey,
            @Value("${savecar.gpt.model:gpt-5-mini}") String model,
            @Value("${savecar.gpt.timeout-seconds:20}") long timeoutSeconds
    ) {
        this.gptWebClient = gptWebClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
    }

    @Override
    public DetailedDiagnosisGptStartResponse startSession(DetailedDiagnosisGptStartRequest request) {
        return invokeChatCompletion(
                START_SYSTEM_PROMPT,
                "현재 자동진단 결과를 바탕으로 상세진단 질문 3개를 생성하라.\n" + toJson(request),
                DetailedDiagnosisGptStartResponse.class
        );
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        return invokeChatCompletion(
                FINALIZE_SYSTEM_PROMPT,
                "최종 점수와 답변 이력을 바탕으로 상세진단 결과를 작성하라.\n" + toJson(request),
                DetailedDiagnosisGptFinalizeResponse.class
        );
    }

    private <T> T invokeChatCompletion(String systemPrompt, String userPrompt, Class<T> responseType) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("savecar.gpt.api-key or OPENAI_API_KEY is required when savecar.gpt.mode=remote.");
        }

        OpenAiChatCompletionResponse response = gptWebClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new OpenAiChatCompletionRequest(
                        model,
                        List.of(new OpenAiMessage("system", systemPrompt), new OpenAiMessage("user", userPrompt)),
                        Map.of("type", "json_object")
                ))
                .retrieve()
                .bodyToMono(OpenAiChatCompletionResponse.class)
                .block(timeout);

        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new IllegalStateException("Detailed diagnosis GPT returned an empty response.");
        }

        String content = response.choices().getFirst().message().content();
        if (content == null || content.isBlank()) {
            throw new IllegalStateException("Detailed diagnosis GPT returned empty message content.");
        }

        try {
            return objectMapper.readValue(stripCodeFence(content), responseType);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to parse detailed diagnosis GPT response: " + content, exception);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize detailed diagnosis GPT request.", exception);
        }
    }

    private String stripCodeFence(String content) {
        String trimmed = content.trim();
        if (!trimmed.startsWith("```")) {
            return trimmed;
        }
        int firstNewline = trimmed.indexOf('\n');
        int lastFence = trimmed.lastIndexOf("```");
        if (firstNewline < 0 || lastFence <= firstNewline) {
            return trimmed;
        }
        return trimmed.substring(firstNewline + 1, lastFence).trim();
    }

    private record OpenAiChatCompletionRequest(
            String model,
            List<OpenAiMessage> messages,
            Map<String, String> response_format
    ) {
    }

    private record OpenAiMessage(
            String role,
            String content
    ) {
    }

    private record OpenAiChatCompletionResponse(
            List<OpenAiChoice> choices
    ) {
    }

    private record OpenAiChoice(
            OpenAiAssistantMessage message
    ) {
    }

    private record OpenAiAssistantMessage(
            String content
    ) {
    }
}
