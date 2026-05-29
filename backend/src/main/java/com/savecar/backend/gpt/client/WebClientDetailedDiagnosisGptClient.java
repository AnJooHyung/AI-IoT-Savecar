package com.savecar.backend.gpt.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeResponse;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartResponse;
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
            Generate a detailed vehicle diagnosis question set.
            Return JSON only.
            Generate exactly 3 concise questions.
            All user-facing text must be natural Korean.
            Keep each question short and driver-friendly.
            Do not add explanations outside JSON.

            Every question must contain:
            - id
            - text
            - choices exactly ["YES", "NO", "UNKNOWN"]
            - answerEffects object with keys YES, NO, UNKNOWN
            - each answerEffect value must be a direct map of ECU feature code to delta

            Allowed ECU feature codes only:
            - ENGINE_COOLANT_TEMPERATURE
            - ENGINE_LOAD
            - ENGINE_RPM
            - SPEED_OBD
            - INTAKE_AIR_TEMPERATURE
            - TIMING_ADVANCE
            - TURBO_BOOST
            - FUEL_FLOW_RATE_HOUR
            - VOLTAGE

            Delta rules:
            - clamp every delta to -0.20 .. 0.20
            - UNKNOWN should be empty or very small
            - do not emit scenario deltas
            - prioritize the most informative follow-up checks first

            Response shape:
            {
              "questions": [
                {
                  "id": "q1",
                  "text": "question",
                  "choices": ["YES", "NO", "UNKNOWN"],
                  "answerEffects": {
                    "YES": {"ENGINE_COOLANT_TEMPERATURE": 0.12},
                    "NO": {"ENGINE_COOLANT_TEMPERATURE": -0.06},
                    "UNKNOWN": {}
                  }
                }
              ]
            }
            """;

    private static final String FINALIZE_SYSTEM_PROMPT = """
            Summarize the final detailed vehicle diagnosis.
            Return JSON only.
            Do not change probabilities or invent new ECU data.
            Use only the provided final ECU probabilities, scenario probabilities, and answered questions.
            All user-facing text must be natural Korean.
            Keep the summary concise.

            Response shape:
            {
              "finalSummary": "short summary",
              "driverExplanation": "driver-facing explanation",
              "recommendedActions": ["action 1", "action 2"],
              "estimatedCost": "cost range"
            }
            """;

    private final WebClient gptWebClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;

    public WebClientDetailedDiagnosisGptClient(
            @Qualifier("gptWebClient") WebClient gptWebClient,
            ObjectMapper objectMapper,
            @Value("${savecar.gpt.api-key:${OPENAI_API_KEY:}}") String apiKey,
            @Value("${savecar.gpt.model:gpt-5-mini}") String model
    ) {
        this.gptWebClient = gptWebClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public DetailedDiagnosisGptStartResponse startSession(DetailedDiagnosisGptStartRequest request) {
        String userPrompt = """
                Build the initial detailed diagnosis question set from the following context.
                Prioritize the strongest ECU candidates first.
                Keep the question set minimal and focused.
                Return JSON only.
                """
                + "\n" + toJson(request);
        return invokeChatCompletion(START_SYSTEM_PROMPT, userPrompt, DetailedDiagnosisGptStartResponse.class);
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        String userPrompt = """
                Create the final driver-facing explanation from the following detailed diagnosis context.
                Keep the wording practical and concise.
                Return JSON only.
                """
                + "\n" + toJson(request);
        return invokeChatCompletion(FINALIZE_SYSTEM_PROMPT, userPrompt, DetailedDiagnosisGptFinalizeResponse.class);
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
                        List.of(
                                new OpenAiMessage("system", systemPrompt),
                                new OpenAiMessage("user", userPrompt)
                        ),
                        Map.of("type", "json_object")
                ))
                .retrieve()
                .bodyToMono(OpenAiChatCompletionResponse.class)
                .block();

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
