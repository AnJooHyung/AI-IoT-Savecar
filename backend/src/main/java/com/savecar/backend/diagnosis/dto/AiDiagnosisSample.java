package com.savecar.backend.diagnosis.dto;

/**
 * 10초 진단 구간 안의 개별 샘플 1건이다.
 */
public record AiDiagnosisSample(
        int offsetSec,
        AiDrivingState driving,
        AiEngineEcu engineEcu,
        AiAirIntakeEcu airIntakeEcu,
        AiExhaustEcu exhaustEcu
) {
}
