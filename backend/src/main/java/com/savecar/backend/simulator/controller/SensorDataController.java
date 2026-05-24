package com.savecar.backend.simulator.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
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
 * simulator가 자동 진단용 Track B payload를 backend로 보낼 때 들어오는 진입점이다.
 *
 * <p>현재는 legacy averaged payload와 newer snapshot payload를 둘 다 받아서
 * simulator 구현 차이를 backend가 흡수한다.</p>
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

    /**
     * payload 모양에 따라 자동 진단 경로를 분기한다.
     *
     * <p>`samples` 필드가 있으면 newer snapshot payload로 보고,
     * 없으면 legacy Track B payload로 처리한다.</p>
     */
    @PostMapping({ApiPaths.SENSOR_DATA, ApiPaths.DIAGNOSIS_BASE + ApiPaths.TRACK_B_AUTO})
    public ResponseEntity<Void> ingestSensorData(@RequestBody JsonNode payload) {
        if (payload.has("samples")) {
            SimulatorSnapshotRequest request = objectMapper.convertValue(payload, SimulatorSnapshotRequest.class);
            validate(request);
            diagnosisOrchestrationService.handleSimulatorSnapshot(request);
            return ResponseEntity.accepted().build();
        }

        LegacyTrackBRequest request = objectMapper.convertValue(payload, LegacyTrackBRequest.class);
        validate(request);
        diagnosisOrchestrationService.handleLegacyTrackBRequest(request);
        return ResponseEntity.accepted().build();
    }

    /**
     * simulator payload의 validation 제약을 직접 검사한다.
     */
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
