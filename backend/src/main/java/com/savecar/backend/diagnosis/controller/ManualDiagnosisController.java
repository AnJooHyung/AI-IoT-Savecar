package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.ManualSymptomDiagnosisService;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ManualDiagnosisController {

    private final ManualSymptomDiagnosisService manualSymptomDiagnosisService;

    public ManualDiagnosisController(ManualSymptomDiagnosisService manualSymptomDiagnosisService) {
        this.manualSymptomDiagnosisService = manualSymptomDiagnosisService;
    }

    @PostMapping(ApiPaths.DIAGNOSIS_BASE + "/manual")
    public ResponseEntity<ManualSymptomDiagnosisResponse> diagnose(
            @Valid @RequestBody ManualSymptomDiagnosisRequest request
    ) {
        return ResponseEntity.ok(manualSymptomDiagnosisService.diagnose(request));
    }
}
