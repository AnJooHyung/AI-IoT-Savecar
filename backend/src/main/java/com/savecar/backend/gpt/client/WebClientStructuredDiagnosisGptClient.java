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

    private static final int AUTO_MAX_COMPLETION_TOKENS = 700;
    private static final int MANUAL_MAX_COMPLETION_TOKENS = 900;
    private static final int MANUAL_RETRY_MAX_COMPLETION_TOKENS = 1400;

    private static final String AUTO_SYSTEM_PROMPT = """
            You are an automotive diagnosis assistant.
            Return JSON only.
            Do not use probability wording.
            Return at most 2 ranked causes.
            Write practical Korean guidance for a driver, not vague summaries.
            Use priorityScore and severityScore as integers from 0 to 100.
            Each ranked cause must contain:
            - rank
            - cause
            - priorityScore
            - severityScore
            - reason
            - evidence
            - checkItems
            The response must match this JSON object:
            {
              "diagnosisType": "AUTO_DIAGNOSIS",
              "status": "WATCH",
              "summary": "string",
              "rankedCauses": [
                {
                  "rank": 1,
                  "cause": "string",
                  "priorityScore": 84,
                  "severityScore": 78,
                  "reason": "string",
                  "evidence": ["string"],
                  "checkItems": ["string"]
                }
              ],
              "actionGuide": ["string"],
              "needRepairShop": true,
              "disclaimer": "string"
            }
            actionGuide should tell the driver what to check first, when to stop driving,
            what to inspect next, and what to tell the repair shop.
            """;

    private static final String MANUAL_SYSTEM_PROMPT = """
            You are an automotive diagnosis assistant.
            Read the user's perceived symptom and return JSON only.
            Do not use probability wording.
            Do not force ECU, cooling, or exhaust scenario wording unless the symptom strongly supports it.
            Return at most 2 ranked causes.
            Each ranked cause must contain:
            - rank
            - cause
            - suspicionScore
            - reason
            - evidence
            - checkItems
            Write practical Korean guidance for a driver.
            Keep every text field concise but actionable.
            Limit evidence to 1 or 2 short items per cause.
            Limit checkItems to 2 short items per cause.
            Limit actionGuide to 4 short items total.
            actionGuide should include what to check now, when to stop driving,
            what symptom details to record, and what to tell a repair shop.
            Make disclaimer one short sentence.
            The response must match this JSON object:
            {
              "diagnosisType": "MANUAL_CHECK",
              "status": "MANUAL_CHECK",
              "userSymptom": "string",
              "summary": "string",
              "rankedCauses": [
                {
                  "rank": 1,
                  "cause": "string",
                  "suspicionScore": 82,
                  "reason": "string",
                  "evidence": ["string"],
                  "checkItems": ["string"]
                }
              ],
              "actionGuide": ["string"],
              "needRepairShop": true,
              "disclaimer": "string"
            }
            """;

    private final WebClient gptWebClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final String manualModel;
    private final Duration autoTimeout;
    private final Duration manualTimeout;

    public WebClientStructuredDiagnosisGptClient(
            @Qualifier("gptWebClient") WebClient gptWebClient,
            ObjectMapper objectMapper,
            @Value("${savecar.gpt.api-key:${OPENAI_API_KEY:}}") String apiKey,
            @Value("${savecar.gpt.model:gpt-5-mini}") String model,
            @Value("${savecar.gpt.manual-model:gpt-4.1-mini}") String manualModel,
            @Value("${savecar.gpt.timeout-seconds:60}") long timeoutSeconds,
            @Value("${savecar.gpt.manual-timeout-seconds:120}") long manualTimeoutSeconds
    ) {
        this.gptWebClient = gptWebClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
        this.manualModel = manualModel;
        this.autoTimeout = Duration.ofSeconds(timeoutSeconds);
        this.manualTimeout = Duration.ofSeconds(manualTimeoutSeconds);
    }

    @Override
    public StructuredDiagnosisGptResponse createAutoDiagnosis(AutoDiagnosisGptRequest request) {
        String userPrompt = "Generate an automatic WATCH diagnosis result from this AI diagnosis payload.\n" + toJson(request);
        return invokeChatCompletion(AUTO_SYSTEM_PROMPT, userPrompt, AUTO_MAX_COMPLETION_TOKENS, autoTimeout, model);
    }

    @Override
    public StructuredDiagnosisGptResponse createManualDiagnosis(ManualDiagnosisGptRequest request) {
        String userPrompt = "Generate a manual symptom-based diagnosis result from this payload.\n" + toJson(request);
        return invokeChatCompletion(
                MANUAL_SYSTEM_PROMPT,
                userPrompt,
                MANUAL_MAX_COMPLETION_TOKENS,
                manualTimeout,
                manualModel,
                true
        );
    }

    private StructuredDiagnosisGptResponse invokeChatCompletion(
            String systemPrompt,
            String userPrompt,
            int maxCompletionTokens,
            Duration timeout,
            String requestedModel
    ) {
        return invokeChatCompletion(systemPrompt, userPrompt, maxCompletionTokens, timeout, requestedModel, false);
    }

    private StructuredDiagnosisGptResponse invokeChatCompletion(
            String systemPrompt,
            String userPrompt,
            int maxCompletionTokens,
            Duration timeout,
            String requestedModel,
            boolean retryOnLengthStop
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("savecar.gpt.api-key or OPENAI_API_KEY is required when savecar.gpt.mode=remote.");
        }

        OpenAiChatCompletionResponse response = gptWebClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new OpenAiChatCompletionRequest(
                        requestedModel,
                        List.of(new OpenAiMessage("system", systemPrompt), new OpenAiMessage("user", userPrompt)),
                        Map.of("type", "json_object"),
                        maxCompletionTokens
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
            if (retryOnLengthStop && "length".equalsIgnoreCase(response.choices().getFirst().finishReason())) {
                return invokeChatCompletion(
                        systemPrompt,
                        userPrompt,
                        Math.max(maxCompletionTokens, MANUAL_RETRY_MAX_COMPLETION_TOKENS),
                        timeout,
                        requestedModel,
                        false
                );
            }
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
            OpenAiAssistantMessage message,
            @com.fasterxml.jackson.annotation.JsonProperty("finish_reason") String finishReason
    ) {
    }

    private record OpenAiAssistantMessage(
            String content
    ) {
    }
}
