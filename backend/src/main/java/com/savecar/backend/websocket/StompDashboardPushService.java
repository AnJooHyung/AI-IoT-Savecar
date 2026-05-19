package com.savecar.backend.websocket;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
/**
 * telemetry와 diagnosis를 실제 STOMP topic으로 push하는 구현이다.
 */
public class StompDashboardPushService implements DashboardPushService {

    private final SimpMessagingTemplate messagingTemplate;

    public StompDashboardPushService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @Override
    public void pushLightTelemetry(LightTelemetryMessage message) {
        messagingTemplate.convertAndSend(WebSocketDestinations.TELEMETRY_LIGHT_TOPIC, message);
    }

    @Override
    public void pushDiagnosis(DashboardDiagnosisMessage message) {
        messagingTemplate.convertAndSend(WebSocketDestinations.DIAGNOSIS_TOPIC, message);
    }

    @Override
    public void pushDashboardCompatibility(DashboardCompatibilityMessage message) {
        messagingTemplate.convertAndSend(WebSocketDestinations.DASHBOARD_TOPIC, message);
    }
}
