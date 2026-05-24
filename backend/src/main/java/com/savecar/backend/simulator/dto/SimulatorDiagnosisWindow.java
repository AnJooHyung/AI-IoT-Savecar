package com.savecar.backend.simulator.dto;

import jakarta.validation.Valid;
import java.time.OffsetDateTime;

/**
 * simulator가 마지막으로 완성한 유효 주행 10초 window를 backend에 넘길 때 사용하는 조회 응답이다.
 *
 * <p>수동 진단은 이 window를 직접 사용해 자동 진단과 같은 성격의 입력 데이터로 판단한다.</p>
 */
public record SimulatorDiagnosisWindow(
        boolean available,
        @Valid LegacyTrackBRequest window,
        OffsetDateTime capturedAt,
        String gearAtCapture
) {
}
