package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.diagnosis.ManualDiagnosisStartRejectedException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisConflictException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisNotFoundException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisService;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerRequest;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisSessionResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.diagnosis.dto.ManualDiagnosisJobResponse;
import com.savecar.backend.diagnosis.dto.PendingDiagnosisCountResponse;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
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

/**
 * dashboard가 요구하는 진단 이력, 상세, review, 수동 진단 시작 API를 제공한다.
 */
@RestController
@RequestMapping(ApiPaths.DIAGNOSES_BASE)
public class DiagnosesController {

    private final DiagnosisHistoryService diagnosisHistoryService;
    private final DiagnosisOrchestrationService diagnosisOrchestrationService;
    private final DetailedDiagnosisService detailedDiagnosisService;

    public DiagnosesController(
            DiagnosisHistoryService diagnosisHistoryService,
            DiagnosisOrchestrationService diagnosisOrchestrationService,
            DetailedDiagnosisService detailedDiagnosisService
    ) {
        this.diagnosisHistoryService = diagnosisHistoryService;
        this.diagnosisOrchestrationService = diagnosisOrchestrationService;
        this.detailedDiagnosisService = detailedDiagnosisService;
    }

    /**
     * dashboard의 진단 이력 화면에서 사용하는 최신순 목록 조회다.
     */
    @GetMapping
    public List<DashboardDiagnosisMessage> listDiagnoses() {
        return diagnosisHistoryService.findAll();
    }

    /**
     * 특정 진단 1건의 상세 정보를 조회한다.
     */
    @GetMapping("/{diagnosisId}")
    public ResponseEntity<DashboardDiagnosisMessage> getDiagnosis(@PathVariable String diagnosisId) {
        return diagnosisHistoryService.findByDiagnosisId(diagnosisId)
                .map(detailedDiagnosisService::enrichDiagnosisDetail)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * 사용자가 해당 진단을 확인 완료했음을 표시한다.
     */
    @PostMapping("/{diagnosisId}" + ApiPaths.DIAGNOSES_REVIEW)
    public ResponseEntity<DashboardDiagnosisMessage> markReviewed(@PathVariable String diagnosisId) {
        return diagnosisHistoryService.markReviewed(diagnosisId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * 아직 확인되지 않은 WATCH 진단 개수를 반환한다.
     */
    @GetMapping(ApiPaths.DIAGNOSES_PENDING_COUNT)
    public PendingDiagnosisCountResponse getPendingCount() {
        return new PendingDiagnosisCountResponse(diagnosisHistoryService.countPendingWatch());
    }

    /**
     * dashboard나 scenario-control이 수동 진단을 시작할 때 호출하는 endpoint다.
     *
     * <p>현재는 고정 vehicleId를 사용하지만, 응답은 즉시 `jobId + STARTED`를 돌려주고
     * 실제 진단 결과는 지연 후 websocket으로 push한다.</p>
     */
    @PostMapping(ApiPaths.DIAGNOSES_MANUAL)
    public ResponseEntity<?> startManualDiagnosis() {
        try {
            String jobId = diagnosisOrchestrationService.handleManualDiagnosisRequest(
                    new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start")
            );
            return ResponseEntity.ok(new ManualDiagnosisJobResponse(jobId, "STARTED"));
        } catch (ManualDiagnosisStartRejectedException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "message",
                    "최근 유효한 주행 10초 데이터가 없어 수동 진단을 시작할 수 없습니다."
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
