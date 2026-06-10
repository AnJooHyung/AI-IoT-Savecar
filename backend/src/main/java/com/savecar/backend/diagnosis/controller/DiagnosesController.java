package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.ManualSymptomDiagnosisService;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisConflictException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisNotFoundException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisService;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerRequest;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisSessionResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.diagnosis.dto.ManualDiagnosisErrorResponse;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisResponse;
import com.savecar.backend.diagnosis.dto.PendingDiagnosisCountResponse;
import com.savecar.backend.gpt.ManualDiagnosisGptException;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.DIAGNOSES_BASE)
public class DiagnosesController {

    private final DiagnosisHistoryService diagnosisHistoryService;
    private final DetailedDiagnosisService detailedDiagnosisService;
    private final ManualSymptomDiagnosisService manualSymptomDiagnosisService;

    public DiagnosesController(
            DiagnosisHistoryService diagnosisHistoryService,
            DetailedDiagnosisService detailedDiagnosisService,
            ManualSymptomDiagnosisService manualSymptomDiagnosisService
    ) {
        this.diagnosisHistoryService = diagnosisHistoryService;
        this.detailedDiagnosisService = detailedDiagnosisService;
        this.manualSymptomDiagnosisService = manualSymptomDiagnosisService;
    }

    @GetMapping
    public List<DashboardDiagnosisMessage> listDiagnoses() {
        return diagnosisHistoryService.findAll();
    }

    @GetMapping("/{diagnosisId}")
    public ResponseEntity<DashboardDiagnosisMessage> getDiagnosis(@PathVariable String diagnosisId) {
        return diagnosisHistoryService.findByDiagnosisId(diagnosisId)
                .map(detailedDiagnosisService::enrichDiagnosisDetail)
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
    public ResponseEntity<?> startManualDiagnosis(
            @Valid @RequestBody ManualSymptomDiagnosisRequest request
    ) {
        try {
            return ResponseEntity.ok(manualSymptomDiagnosisService.diagnose(request));
        } catch (ManualDiagnosisGptException ex) {
            return ResponseEntity.status(ex.httpStatus()).body(new ManualDiagnosisErrorResponse(
                    ex.code(),
                    ex.getMessage(),
                    ex.retryable()
            ));
        }
    }

    @PostMapping("/{diagnosisId}" + ApiPaths.DIAGNOSES_DETAIL + ApiPaths.DIAGNOSES_DETAIL_START)
    public ResponseEntity<?> startDetailedDiagnosis(@PathVariable String diagnosisId) {
        try {
            DetailedDiagnosisStartResponse response = detailedDiagnosisService.startSession(diagnosisId);
            return ResponseEntity.ok(response);
        } catch (DetailedDiagnosisNotFoundException ex) {
            return ResponseEntity.notFound().build();
        } catch (DetailedDiagnosisConflictException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/{diagnosisId}" + ApiPaths.DIAGNOSES_DETAIL + ApiPaths.DIAGNOSES_DETAIL_ANSWER)
    public ResponseEntity<?> answerDetailedDiagnosis(
            @PathVariable String diagnosisId,
            @Valid @RequestBody DetailedDiagnosisAnswerRequest request
    ) {
        try {
            DetailedDiagnosisAnswerResponse response = detailedDiagnosisService.answerQuestion(diagnosisId, request);
            return ResponseEntity.ok(response);
        } catch (DetailedDiagnosisNotFoundException ex) {
            return ResponseEntity.notFound().build();
        } catch (DetailedDiagnosisConflictException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
        }
    }

    @GetMapping("/{diagnosisId}" + ApiPaths.DIAGNOSES_DETAIL)
    public ResponseEntity<?> getDetailedDiagnosis(@PathVariable String diagnosisId) {
        try {
            DetailedDiagnosisSessionResponse response = detailedDiagnosisService.getSession(diagnosisId);
            return ResponseEntity.ok(response);
        } catch (DetailedDiagnosisNotFoundException ex) {
            return ResponseEntity.notFound().build();
        }
    }
}
