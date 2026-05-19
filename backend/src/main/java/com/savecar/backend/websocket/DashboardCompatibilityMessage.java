package com.savecar.backend.websocket;

/**
 * telemetry, diagnosis, guidance를 한 프레임에 묶는 예전 호환용 메시지다.
 */
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;

public record DashboardCompatibilityMessage(
        LightTelemetryMessage telemetry,
        BackendDiagnosisResultMessage diagnosis,
        BackendWatchGuidanceMessage watchGuidance
) {
}
