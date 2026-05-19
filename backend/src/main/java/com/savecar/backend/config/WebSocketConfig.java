package com.savecar.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
/**
 * dashboard와 backend 사이의 STOMP websocket 통신을 설정한다.
 *
 * <p>dashboard는 /ws endpoint로 연결하고, backend는 /topic 아래로
 * telemetry와 diagnosis 메시지를 push한다.</p>
 */
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Value("${savecar.websocket.endpoint}")
    private String endpoint;

    @Value("${savecar.websocket.topic}")
    private String topicPrefix;

    @Value("${savecar.websocket.application-prefix}")
    private String applicationPrefix;

    @Override
    /**
     * STOMP endpoint를 등록한다.
     *
     * <p>/ws는 현재 dashboard가 직접 사용하는 기본 websocket endpoint이고,
     * /ws-sockjs와 /ws/dashboard는 기존 호환성을 위한 보조 endpoint다.</p>
     */
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint(endpoint).setAllowedOriginPatterns("*");
        registry.addEndpoint(endpoint + "-sockjs").setAllowedOriginPatterns("*").withSockJS();
        registry.addEndpoint(endpoint + "/dashboard").setAllowedOriginPatterns("*").withSockJS();
    }

    @Override
    /**
     * /topic prefix를 simple broker로 열고, /app prefix를 application destination으로 사용한다.
     */
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker(topicPrefix);
        registry.setApplicationDestinationPrefixes(applicationPrefix);
    }
}
