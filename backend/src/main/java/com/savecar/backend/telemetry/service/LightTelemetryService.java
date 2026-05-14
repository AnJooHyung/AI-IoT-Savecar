package com.savecar.backend.telemetry.service;

import com.savecar.backend.telemetry.dto.LightTelemetryRequest;

public interface LightTelemetryService {

    void handleLightTelemetry(LightTelemetryRequest request);
}
