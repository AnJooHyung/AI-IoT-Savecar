package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.diagnosis.dto.ManualDiagnosisJobResponse;
import com.savecar.backend.diagnosis.dto.PendingDiagnosisCountResponse;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * dashboard 최신 계약이 요구하는 진단 이력/상세/review/수동 진단 API를 제공하는 controller다.
 */
@RestController
@RequestMapping(ApiPaths.DIAGNOSES_BASE)
public class DiagnosesController {

    private final DiagnosisHistoryService diagnosisHistoryService;
    private final DiagnosisOrchestrationService diagnosisOrchestrationService;

    public DiagnosesController(
            DiagnosisHistoryService diagnosisHistoryService,
            DiagnosisOrchestrationService diagnosisOrchestrationService
    ) {
        this.diagnosisHistoryService = diagnosisHistoryService;
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
    }

    @GetMapping
    public List<DashboardDiagnosisMessage> listDiagnoses() {
        return diagnosisHistoryService.findAll();
    }

    @GetMapping("/{diagnosisId}")
    public ResponseEntity<DashboardDiagnosisMessage> getDiagnosis(@PathVariable String diagnosisId) {
        return diagnosisHistoryService.findByDiagnosisId(diagnosisId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{diagnosisId}" + ApiPaths.DIAGNOSES_REVIEW)
    public ResponseEntity<DashboardDiagnosisMessage> markReviewed(@PathVariable String diagnosisId) {
        return diagnosisHistoryService.markReviewed(diagnosisId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping(ApiPaths.DIAGNOSES_PENDING_COUNT)
    public PendingDiagnosisCountResponse getPendingCount() {
        return new PendingDiagnosisCountResponse(diagnosisHistoryService.countPendingWatch());
    }

    @PostMapping(ApiPaths.DIAGNOSES_MANUAL)
    public ManualDiagnosisJobResponse startManualDiagnosis() {
        String jobId = diagnosisOrchestrationService.handleManualDiagnosisRequest(
                new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start")
        );
        return new ManualDiagnosisJobResponse(jobId, "STARTED");
    }
}
