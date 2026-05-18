package com.savecar.backend.telemetry.service;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.telemetry.dto.LightTelemetryRequest;
import com.savecar.backend.websocket.DashboardPushService;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class DefaultLightTelemetryService implements LightTelemetryService {

    private final DashboardPushService dashboardPushService;

    public DefaultLightTelemetryService(DashboardPushService dashboardPushService) {
        this.dashboardPushService = dashboardPushService;
    }

    @Override
    public void handleLightTelemetry(LightTelemetryRequest request) {
        LightTelemetryMessage message = new LightTelemetryMessage(
                request.vehicleId(),
                request.speedKmh(),
                request.speedKmh(),
                request.rpm(),
                request.gear(),
                Instant.now()
        );

        dashboardPushService.pushLightTelemetry(message);
    }
}
