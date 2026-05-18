package com.savecar.backend.websocket;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;

public interface DashboardPushService {

    void pushLightTelemetry(LightTelemetryMessage message);

    void pushDiagnosis(DashboardDiagnosisMessage message);

    void pushDashboardCompatibility(DashboardCompatibilityMessage message);
}
