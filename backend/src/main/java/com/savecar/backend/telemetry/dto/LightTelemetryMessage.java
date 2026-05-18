package com.savecar.backend.telemetry.dto;

import java.time.Instant;

public record LightTelemetryMessage(
        String vehicleId,
        Integer speed,
        Integer speedKmh,
        Integer rpm,
        String gear,
        Instant receivedAt
) {
}
