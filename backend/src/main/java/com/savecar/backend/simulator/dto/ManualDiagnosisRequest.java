package com.savecar.backend.simulator.dto;

/**
 * 사용자가 "진단 시작" 버튼을 눌렀을 때 backend로 들어오는 수동 진단 요청이다.
 */
import jakarta.validation.constraints.NotBlank;

public record ManualDiagnosisRequest(
        @NotBlank String vehicleId,
        String requestedBy,
        String reason
) {
}
