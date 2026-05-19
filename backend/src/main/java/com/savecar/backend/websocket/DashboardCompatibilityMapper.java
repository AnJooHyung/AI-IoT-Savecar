package com.savecar.backend.websocket;

import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
/**
 * backend 내부 객체를 호환성 목적의 dashboard message로 바꾸는 매퍼다.
 */
public class DashboardCompatibilityMapper {

    public DashboardCompatibilityMessage toCompatibilityMessage(
            LightTelemetryMessage telemetry,
            DiagnosisResult diagnosisResult,
            Optional<WatchGuidance> watchGuidance
    ) {
        return new DashboardCompatibilityMessage(
                telemetry,
                new BackendDiagnosisResultMessage(
                        diagnosisResult.vehicleId(),
                        diagnosisResult.timestamp(),
                        diagnosisResult.status(),
                        diagnosisResult.anomalyScore(),
                        diagnosisResult.thresholdExcess(),
                        mapCauseCandidates(diagnosisResult.causeCandidates()),
                        diagnosisResult.confidence(),
                        mapEvidence(diagnosisResult.evidence())
                ),
                watchGuidance.map(this::mapGuidance).orElse(null)
        );
    }

    private List<BackendCauseCandidateMessage> mapCauseCandidates(List<CauseCandidate> candidates) {
        if (candidates == null) {
            return List.of();
        }
        return candidates.stream()
                .map(candidate -> new BackendCauseCandidateMessage(
                        candidate.code(),
                        candidate.label(),
                        candidate.confidence()
                ))
                .toList();
    }

    private List<BackendEvidenceItemMessage> mapEvidence(List<EvidenceItem> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .map(item -> new BackendEvidenceItemMessage(
                        item.signalName(),
                        item.observedValue(),
                        item.baselineValue(),
                        item.deviation()
                ))
                .toList();
    }

    private BackendWatchGuidanceMessage mapGuidance(WatchGuidance guidance) {
        return new BackendWatchGuidanceMessage(
                guidance.checklist(),
                guidance.driverExplanation(),
                guidance.recommendedActions(),
                guidance.estimatedCost(),
                guidance.finalSummary()
        );
    }
}
