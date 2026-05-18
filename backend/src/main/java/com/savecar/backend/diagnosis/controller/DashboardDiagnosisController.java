package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardDiagnosisController {

    private final DiagnosisOrchestrationService diagnosisOrchestrationService;

    public DashboardDiagnosisController(DiagnosisOrchestrationService diagnosisOrchestrationService) {
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
    }

    @PostMapping(ApiPaths.DASHBOARD_BASE + ApiPaths.MANUAL_DIAGNOSIS_REQUEST)
    public ResponseEntity<Void> requestDiagnosis(@Valid @RequestBody ManualDiagnosisRequest request) {
        diagnosisOrchestrationService.handleManualDiagnosisRequest(request);
        return ResponseEntity.accepted().build();
    }
}
