package com.savecar.backend.diagnosis.dto;

/**
 * 아직 확인되지 않은 WATCH 진단 건수를 frontend에 전달하는 응답이다.
 */
public record PendingDiagnosisCountResponse(
        long count
) {
}
