package com.savecar.backend.websocket;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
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
    public void pushDiagnosis(DiagnosisPushMessage message) {
        messagingTemplate.convertAndSend(WebSocketDestinations.DASHBOARD_TOPIC, message);
    }
}
