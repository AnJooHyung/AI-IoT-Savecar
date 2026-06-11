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

    private static final int START_MAX_COMPLETION_TOKENS = 1000;
    private static final int FINALIZE_MAX_COMPLETION_TOKENS = 1200;

    private static final String START_SYSTEM_PROMPT = """
            You are an automotive detailed diagnosis assistant.
            Return JSON only.
            Generate exactly 3 questions in Korean.
            The questions must focus only on the primary scenario in the payload.
            Do not mix maintenance logic from the opposite scenario when doNotMixScenarioGuidance is true.
            Use only YES, NO, UNKNOWN.
            Keep each question concrete and driver-observable.
            Each answer effect must contain causeScoreDelta and sensorScoreDelta.
            causeScoreDelta values must stay within -20..20.
            sensorScoreDelta values must stay within -20.0..20.0.
            The response must match this JSON object:
            {
              "questions": [
                {
                  "id": "q1",
                  "text": "string",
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
            You are an automotive detailed diagnosis assistant.
            Return JSON only.
            Write clear Korean guidance for the driver based only on the primary scenario in the payload.
            Do not mix repair guidance from the opposite scenario when doNotMixScenarioGuidance is true.
            recommendedActions must contain 4 to 6 short, actionable items.
            Include:
            - immediate check
            - when to stop driving
            - self-check order
            - what to ask the repair shop to inspect
            - which logs or symptoms to report
            The response must match this JSON object:
            {
              "finalSummary": "string",
              "driverExplanation": "string",
              "recommendedActions": ["string"],
              "estimatedCost": "string"
            }
            """;

    private final WebClient gptWebClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String startModel;
    private final String finalizeModel;
    private final Duration startTimeout;
    private final Duration finalizeTimeout;

    public WebClientDetailedDiagnosisGptClient(
            @Qualifier("gptWebClient") WebClient gptWebClient,
            ObjectMapper objectMapper,
            @Value("${savecar.gpt.api-key:${OPENAI_API_KEY:}}") String apiKey,
            @Value("${savecar.gpt.detail-start-model:${savecar.gpt.model:gpt-5.4-mini}}") String startModel,
            @Value("${savecar.gpt.detail-final-model:gpt-5.5}") String finalizeModel,
            @Value("${savecar.gpt.detail-start-timeout-seconds:${savecar.gpt.timeout-seconds:60}}") long startTimeoutSeconds,
            @Value("${savecar.gpt.detail-final-timeout-seconds:90}") long finalizeTimeoutSeconds
    ) {
        this.gptWebClient = gptWebClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.startModel = startModel;
        this.finalizeModel = finalizeModel;
        this.startTimeout = Duration.ofSeconds(startTimeoutSeconds);
        this.finalizeTimeout = Duration.ofSeconds(finalizeTimeoutSeconds);
    }

    @Override
    public DetailedDiagnosisGptStartResponse startSession(DetailedDiagnosisGptStartRequest request) {
        return invokeChatCompletion(
                START_SYSTEM_PROMPT,
                "Generate exactly 3 detailed diagnosis questions from this payload.\n" + toJson(request),
                startModel,
                START_MAX_COMPLETION_TOKENS,
                startTimeout,
                DetailedDiagnosisGptStartResponse.class
        );
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        return invokeChatCompletion(
                FINALIZE_SYSTEM_PROMPT,
                "Generate the final detailed diagnosis result from this payload.\n" + toJson(request),
                finalizeModel,
                FINALIZE_MAX_COMPLETION_TOKENS,
                finalizeTimeout,
                DetailedDiagnosisGptFinalizeResponse.class
        );
    }

    private <T> T invokeChatCompletion(
            String systemPrompt,
            String userPrompt,
            String model,
            int maxCompletionTokens,
            Duration timeout,
            Class<T> responseType
    ) {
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
                        Map.of("type", "json_object"),
                        maxCompletionTokens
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
            Map<String, String> response_format,
            @com.fasterxml.jackson.annotation.JsonProperty("max_completion_tokens") Integer maxCompletionTokens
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
