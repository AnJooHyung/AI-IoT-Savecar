package com.savecar.backend.telemetry.service;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.telemetry.dto.LightTelemetryRequest;
import com.savecar.backend.websocket.DashboardPushService;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
/**
 * Track A 요청을 dashboard용 websocket 메시지로 바꿔 push하는 기본 구현이다.
 *
 * <p>현재 정책상 Track A는 DB 저장 없이 실시간 화면 반영만 수행한다.</p>
 */
public class DefaultLightTelemetryService implements LightTelemetryService {

    private final DashboardPushService dashboardPushService;

    public DefaultLightTelemetryService(DashboardPushService dashboardPushService) {
        this.dashboardPushService = dashboardPushService;
    }

    @Override
    /**
     * Track A request를 frontend 친화적인 메시지로 변환한 뒤 websocket topic으로 보낸다.
     */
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
