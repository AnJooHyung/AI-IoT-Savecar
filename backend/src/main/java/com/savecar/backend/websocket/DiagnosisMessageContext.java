package com.savecar.backend.websocket;

import com.savecar.backend.common.DiagnosisTriggerType;
import java.time.Instant;

/**
 * dashboard 진단 payload를 만들 때 진단 생성 메타데이터를 함께 전달하는 컨텍스트다.
 */
public record DiagnosisMessageContext(
        String diagnosisId,
        Instant detectedAt,
        boolean reviewed,
        DiagnosisTriggerType triggerType,
        String jobId
) {
}
