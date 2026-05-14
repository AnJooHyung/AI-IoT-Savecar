package com.savecar.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Bean
    @Qualifier("simulatorWebClient")
    public WebClient simulatorWebClient(
            WebClient.Builder builder,
            @Value("${savecar.simulator.base-url}") String simulatorBaseUrl
    ) {
        return builder.baseUrl(simulatorBaseUrl).build();
    }

    @Bean
    @Qualifier("diagnosisWebClient")
    public WebClient diagnosisWebClient(
            WebClient.Builder builder,
            @Value("${savecar.diagnosis.base-url}") String diagnosisBaseUrl
    ) {
        return builder.baseUrl(diagnosisBaseUrl).build();
    }

    @Bean
    @Qualifier("gptWebClient")
    public WebClient gptWebClient(
            WebClient.Builder builder,
            @Value("${savecar.gpt.base-url}") String gptBaseUrl
    ) {
        return builder.baseUrl(gptBaseUrl).build();
    }
}
