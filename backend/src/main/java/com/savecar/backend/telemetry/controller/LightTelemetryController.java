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
public class LightTelemetryController {

    private final LightTelemetryService lightTelemetryService;

    public LightTelemetryController(LightTelemetryService lightTelemetryService) {
        this.lightTelemetryService = lightTelemetryService;
    }

    @PostMapping(ApiPaths.TELEMETRY_LIGHT)
    public ResponseEntity<Void> ingestLightTelemetry(@Valid @RequestBody LightTelemetryRequest request) {
        lightTelemetryService.handleLightTelemetry(request);
        return ResponseEntity.accepted().build();
    }
}
