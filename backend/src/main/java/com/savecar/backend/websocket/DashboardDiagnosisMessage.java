package com.savecar.backend.websocket;

/**
 * dashboard 화면이 바로 사용할 최종 진단 view-model이다.
 */
import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import java.time.Instant;
import java.util.List;

public record DashboardDiagnosisMessage(
        String diagnosisId,
        Instant detectedAt,
        boolean reviewed,
        VehicleStatus status,
        DiagnosisTriggerType triggerType,
        String jobId,
        String title,
        Integer anomalyProbability,
        String message,
        List<DiagnosisEvidenceView> evidence,
        List<DiagnosisCauseView> causes,
        List<DiagnosisChecklistItemView> checklist,
        DiagnosisSolutionView solution
) {
}
