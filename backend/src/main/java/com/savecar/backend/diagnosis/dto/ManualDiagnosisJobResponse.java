package com.savecar.backend.diagnosis.dto;

/**
 * 수동 진단 시작 요청 직후 frontend에 반환하는 job 시작 응답이다.
 */
public record ManualDiagnosisJobResponse(
        String jobId,
        String status
) {
}
