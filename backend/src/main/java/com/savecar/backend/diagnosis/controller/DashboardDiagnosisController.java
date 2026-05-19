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
/**
 * 사용자의 수동 진단 요청을 받는 controller다.
 *
 * <p>"진단 시작" 버튼은 simulator 상태를 바꾸는 것이 아니라,
 * 현재 상태를 기준으로 backend에게 즉시 진단을 수행하라고 요청한다.</p>
 */
public class DashboardDiagnosisController {

    private final DiagnosisOrchestrationService diagnosisOrchestrationService;

    public DashboardDiagnosisController(DiagnosisOrchestrationService diagnosisOrchestrationService) {
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
    }

    @PostMapping(ApiPaths.DASHBOARD_BASE + ApiPaths.MANUAL_DIAGNOSIS_REQUEST)
    /**
     * 수동 진단 요청을 진단 오케스트레이션 서비스로 전달한다.
     */
    public ResponseEntity<Void> requestDiagnosis(@Valid @RequestBody ManualDiagnosisRequest request) {
        diagnosisOrchestrationService.handleManualDiagnosisRequest(request);
        return ResponseEntity.accepted().build();
    }
}
