package com.savecar.backend.simulator.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SensorDataController {

    private final DiagnosisOrchestrationService diagnosisOrchestrationService;

    public SensorDataController(DiagnosisOrchestrationService diagnosisOrchestrationService) {
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
    }

    @PostMapping(ApiPaths.SENSOR_DATA)
    public ResponseEntity<Void> ingestSensorData(@Valid @RequestBody SimulatorSnapshotRequest request) {
        diagnosisOrchestrationService.handleSimulatorSnapshot(request);
        return ResponseEntity.accepted().build();
    }
}
