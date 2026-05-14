package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.DASHBOARD_BASE)
public class DiagnosisRequestController {

    private final DiagnosisOrchestrationService diagnosisOrchestrationService;

    public DiagnosisRequestController(DiagnosisOrchestrationService diagnosisOrchestrationService) {
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
    }

    @PostMapping(ApiPaths.MANUAL_DIAGNOSIS_REQUEST)
    public ResponseEntity<Void> requestManualDiagnosis(@Valid @RequestBody ManualDiagnosisRequest request) {
        diagnosisOrchestrationService.requestManualDiagnosis(request);
        return ResponseEntity.accepted().build();
    }
}
