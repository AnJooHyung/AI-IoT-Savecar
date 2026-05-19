package com.savecar.backend.telemetry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * simulator가 backend로 보내는 Track A light telemetry 요청 DTO다.
 *
 * <p>Track A는 실시간 표시용 주행값만 담고, 저장보다는 dashboard websocket push를
 * 우선하는 경량 계약으로 사용된다.</p>
 */
public record LightTelemetryRequest(
        @NotBlank String vehicleId,
        @NotNull Integer speedKmh,
        @NotNull Integer rpm,
        @NotBlank @Pattern(regexp = "P|R|N|D") String gear
) {
}
