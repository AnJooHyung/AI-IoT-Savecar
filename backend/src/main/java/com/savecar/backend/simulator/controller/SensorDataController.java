package com.savecar.backend.simulator.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.EcuWindowRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Entry point for simulator Track B payloads.
 *
 * <p>The main Track B contract is now sequence-based {@link EcuWindowRequest}. The older
 * simulator snapshot contract is still accepted when the payload has a {@code source}
 * field, because it targets the AI-style snapshot path rather than the main Track B flow.</p>
 */
@RestController
public class SensorDataController {

    private final DiagnosisOrchestrationService diagnosisOrchestrationService;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public SensorDataController(
            DiagnosisOrchestrationService diagnosisOrchestrationService,
            ObjectMapper objectMapper,
            Validator validator
    ) {
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    @PostMapping({ApiPaths.SENSOR_DATA, ApiPaths.DIAGNOSIS_BASE + ApiPaths.TRACK_B_AUTO})
    public ResponseEntity<Void> ingestSensorData(@RequestBody JsonNode payload) {
        if (payload.has("source")) {
            SimulatorSnapshotRequest request = objectMapper.convertValue(payload, SimulatorSnapshotRequest.class);
            validate(request);
            diagnosisOrchestrationService.handleSimulatorSnapshot(request);
            return ResponseEntity.accepted().build();
        }

        EcuWindowRequest request = objectMapper.convertValue(payload, EcuWindowRequest.class);
        validate(request);
        diagnosisOrchestrationService.handleEcuWindowRequest(request);
        return ResponseEntity.accepted().build();
    }

    private <T> void validate(T request) {
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid simulator payload",
                    new ConstraintViolationException(violations)
            );
        }
    }
}
