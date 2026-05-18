package com.savecar.backend.websocket;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;

public record DashboardCompatibilityMessage(
        LightTelemetryMessage telemetry,
        BackendDiagnosisResultMessage diagnosis,
        BackendWatchGuidanceMessage watchGuidance
) {
}
