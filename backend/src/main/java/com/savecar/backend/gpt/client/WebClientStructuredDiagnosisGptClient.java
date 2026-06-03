package com.savecar.backend.gpt.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.gpt.dto.AutoDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.ManualDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;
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
public class WebClientStructuredDiagnosisGptClient implements StructuredDiagnosisGptClient {

    private static final String AUTO_SYSTEM_PROMPT = """
            너는 차량 자동진단 결과를 해석하는 전문가다.
            입력으로 들어온 AI 모델 결과를 바탕으로 반드시 JSON만 반환하라.
            확률 표현은 쓰지 말고 rank, priorityScore, severityScore만 사용하라.
            기본 원인 후보는 배기/촉매 과열과 냉각 성능 저하다.
            원인 후보는 최대 2개만 반환하라.
            각 원인마다 reason은 1~2문장으로 작성하라.
            각 원인마다 checkItems는 3~5개 이상으로 구체적으로 작성하라.
            actionGuide는 4~6개 이상으로 작성하고, 사용자가 바로 실행할 수 있는 순서로 정리하라.
            단정적 표현을 피하고, 사용자가 읽기 쉬운 자연스러운 한국어만 사용하라.

            응답 형식:
            {
              "diagnosisType": "AUTO_DIAGNOSIS",
              "status": "WATCH",
              "summary": "요약",
              "rankedCauses": [
                {
                  "rank": 1,
                  "cause": "배기/촉매 과열",
                  "priorityScore": 84,
                  "severityScore": 78,
                  "reason": "설명",
                  "evidence": ["근거1"],
                  "checkItems": ["점검항목1", "점검항목2", "점검항목3"]
                }
              ],
              "actionGuide": ["조치1", "조치2", "조치3", "조치4"],
              "needRepairShop": true,
              "disclaimer": "안내 문구"
            }
            """;

    private static final String MANUAL_SYSTEM_PROMPT = """
            너는 차량 사용자의 체감 증상을 바탕으로 점검 가이드를 정리하는 전문가다.
            입력은 userSymptom만 사용하며 반드시 JSON만 반환하라.
            확률 표현은 쓰지 말고 필요하면 suspicionScore를 사용하라.
            원인 후보는 최대 3개까지 반환하라.
            각 원인마다 reason은 1~2문장으로 작성하라.
            각 원인마다 checkItems는 3~5개 이상으로 구체적으로 작성하라.
            actionGuide는 4~6개 이상으로 작성하고, 사용자가 바로 실행할 수 있는 순서로 정리하라.
            단정적 표현을 피하고, 사용자가 읽기 쉬운 자연스러운 한국어만 사용하라.

            응답 형식:
            {
              "diagnosisType": "MANUAL_CHECK",
              "status": "MANUAL_CHECK",
              "userSymptom": "원문",
              "summary": "요약",
              "rankedCauses": [
                {
                  "rank": 1,
                  "cause": "배기/촉매 과열",
                  "suspicionScore": 82,
                  "reason": "설명",
                  "evidence": ["근거1"],
                  "checkItems": ["점검항목1", "점검항목2", "점검항목3"]
                }
              ],
              "actionGuide": ["조치1", "조치2", "조치3", "조치4"],
              "needRepairShop": true,
              "disclaimer": "안내 문구"
            }
            """;

    private final WebClient gptWebClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final Duration timeout;

    public WebClientStructuredDiagnosisGptClient(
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
    public StructuredDiagnosisGptResponse createAutoDiagnosis(AutoDiagnosisGptRequest request) {
        String userPrompt = "다음 AI 모델 결과를 바탕으로 자동진단 결과를 작성하라.\n" + toJson(request);
        return invokeChatCompletion(AUTO_SYSTEM_PROMPT, userPrompt);
    }

    @Override
    public StructuredDiagnosisGptResponse createManualDiagnosis(ManualDiagnosisGptRequest request) {
        String userPrompt = "다음 사용자 체감 증상을 바탕으로 수동진단 결과를 작성하라.\n" + toJson(request);
        return invokeChatCompletion(MANUAL_SYSTEM_PROMPT, userPrompt);
    }

    private StructuredDiagnosisGptResponse invokeChatCompletion(String systemPrompt, String userPrompt) {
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
            throw new IllegalStateException("GPT diagnosis response is empty.");
        }

        String content = response.choices().getFirst().message().content();
        if (content == null || content.isBlank()) {
            throw new IllegalStateException("GPT diagnosis content is empty.");
        }

        try {
            return objectMapper.readValue(stripCodeFence(content), StructuredDiagnosisGptResponse.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to parse GPT diagnosis response: " + content, exception);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize GPT diagnosis request.", exception);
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
