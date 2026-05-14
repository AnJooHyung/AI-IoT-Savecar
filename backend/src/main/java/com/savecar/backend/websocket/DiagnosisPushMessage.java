package com.savecar.backend.websocket;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;

public record DiagnosisPushMessage(
        LightTelemetryMessage telemetry,
        DiagnosisResult diagnosis,
        WatchGuidance watchGuidance
) {
}
