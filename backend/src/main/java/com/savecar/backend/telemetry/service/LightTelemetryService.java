package com.savecar.backend.telemetry.service;

import com.savecar.backend.telemetry.dto.LightTelemetryRequest;

/**
 * Track A light telemetry 처리 인터페이스다.
 *
 * <p>controller는 검증만 맡고, 실제 broadcast 생성과 push는 이 service 계층에서 담당한다.</p>
 */
public interface LightTelemetryService {

    void handleLightTelemetry(LightTelemetryRequest request);
}
