package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
@ConditionalOnProperty(name = "savecar.gpt.mode", havingValue = "remote")
/**
 * 실제 외부 GPT API를 호출할 remote client skeleton이다.
 */
public class WebClientGptClient implements GptClient {

    private final WebClient gptWebClient;

    public WebClientGptClient(@Qualifier("gptWebClient") WebClient gptWebClient) {
        this.gptWebClient = gptWebClient;
    }

    @Override
    public WatchGuidance requestWatchGuidance(GptGuidanceRequest request) {
        throw new UnsupportedOperationException("GPT client skeleton is not implemented yet.");
    }
}
