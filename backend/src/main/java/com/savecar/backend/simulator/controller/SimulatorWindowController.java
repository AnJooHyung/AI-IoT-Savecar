package com.savecar.backend.simulator.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.EcuWindow;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.DIAGNOSIS_BASE)
public class SimulatorWindowController {

    private final DiagnosisOrchestrationService diagnosisOrchestrationService;

    public SimulatorWindowController(DiagnosisOrchestrationService diagnosisOrchestrationService) {
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
    }

    @PostMapping(ApiPaths.TRACK_B_AUTO)
    public ResponseEntity<Void> ingestAutomaticWindow(@Valid @RequestBody EcuWindow window) {
        diagnosisOrchestrationService.handleAutomaticWindow(window);
        return ResponseEntity.accepted().build();
    }
}
