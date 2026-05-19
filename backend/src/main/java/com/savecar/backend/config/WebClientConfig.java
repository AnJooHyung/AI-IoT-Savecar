package com.savecar.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
/**
 * simulator, AI server, GPT API에 접근할 WebClient bean을 제공하는 설정이다.
 *
 * <p>실제 외부 연동 구현이 바뀌더라도 base URL과 client 구성을 이 레이어에서
 * 분리해 두면 service 쪽 로직을 단순하게 유지할 수 있다.</p>
 */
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
