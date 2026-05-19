package com.savecar.backend.websocket;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;

/**
 * dashboard websocket push를 추상화한 서비스 계약이다.
 */
public interface DashboardPushService {

    void pushLightTelemetry(LightTelemetryMessage message);

    void pushDiagnosis(DashboardDiagnosisMessage message);

    void pushDashboardCompatibility(DashboardCompatibilityMessage message);
}
