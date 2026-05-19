package com.savecar.backend.diagnosis.dto;

/**
 * AI 입력에서 공통으로 참조하는 주행 상태 묶음이다.
 */
public record AiDrivingState(
        Double km,
        Integer speed,
        Integer rpm,
        String gear
) {
}
