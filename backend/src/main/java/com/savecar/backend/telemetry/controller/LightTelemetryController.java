package com.savecar.backend.telemetry.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.telemetry.dto.LightTelemetryRequest;
import com.savecar.backend.telemetry.service.LightTelemetryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.TELEMETRY_BASE)
/**
 * Track A light telemetry 수신 endpoint다.
 *
 * <p>simulator가 1초마다 보내는 기본 주행값을 받아서 DB에는 저장하지 않고,
 * 즉시 websocket으로 dashboard에 전달하는 흐름의 시작점이다.</p>
 */
public class LightTelemetryController {

    private final LightTelemetryService lightTelemetryService;

    public LightTelemetryController(LightTelemetryService lightTelemetryService) {
        this.lightTelemetryService = lightTelemetryService;
    }

    @PostMapping(ApiPaths.TELEMETRY_LIGHT)
    /**
     * 유효성 검사를 통과한 Track A payload를 service로 넘긴다.
     */
    public ResponseEntity<Void> ingestLightTelemetry(@Valid @RequestBody LightTelemetryRequest request) {
        lightTelemetryService.handleLightTelemetry(request);
        return ResponseEntity.accepted().build();
    }
}
