package com.savecar.backend.websocket;

/**
 * dashboard가 구독하는 websocket topic 경로 상수 모음이다.
 */
public final class WebSocketDestinations {

    public static final String DIAGNOSIS_TOPIC = "/topic/diagnosis";
    public static final String DASHBOARD_TOPIC = "/topic/dashboard";
    public static final String TELEMETRY_LIGHT_TOPIC = "/topic/telemetry/light";

    private WebSocketDestinations() {
    }
}
