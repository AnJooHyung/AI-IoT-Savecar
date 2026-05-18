package com.savecar.backend.websocket;

import com.savecar.backend.common.VehicleStatus;
import java.util.List;

public record DashboardDiagnosisMessage(
        VehicleStatus status,
        String title,
        Integer anomalyProbability,
        String message,
        List<DiagnosisEvidenceView> evidence,
        List<DiagnosisCauseView> causes,
        List<DiagnosisChecklistItemView> checklist,
        DiagnosisSolutionView solution
) {
}
