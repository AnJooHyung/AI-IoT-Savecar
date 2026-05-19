package com.savecar.backend.telemetry.dto;

import java.time.Instant;

/**
 * dashboard가 바로 표시할 수 있도록 단순화한 Track A websocket payload다.
 *
 * <p>frontend는 speed, rpm, gear를 즉시 사용하고, vehicleId와 receivedAt은
 * 디버깅이나 추후 확장용으로 함께 전달된다.</p>
 */
public record LightTelemetryMessage(
        String vehicleId,
        Integer speed,
        Integer speedKmh,
        Integer rpm,
        String gear,
        Instant receivedAt
) {
}
