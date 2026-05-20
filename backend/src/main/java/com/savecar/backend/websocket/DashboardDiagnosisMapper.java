package com.savecar.backend.websocket;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * backend 내부 diagnosis 결과를 dashboard 전용 payload로 바꾸는 mapper다.
 * 최신 dashboard는 websocket 한 건에도 diagnosisId, review 상태, triggerType까지 같이 기대한다.
 */
@Component
public class DashboardDiagnosisMapper {

    public DashboardDiagnosisMessage toDashboardDiagnosisMessage(
            DiagnosisResult diagnosisResult,
            Optional<WatchGuidance> watchGuidance,
            DiagnosisMessageContext context
    ) {
        List<DiagnosisCauseView> causes = mapCauses(diagnosisResult.causeCandidates());
        List<DiagnosisEvidenceView> evidence = mapEvidence(diagnosisResult.evidence());
        int anomalyProbability = resolveAnomalyProbability(diagnosisResult);
        String primaryCause = causes.isEmpty() ? "정상 주행 상태" : causes.get(0).name();

        if (diagnosisResult.status() == VehicleStatus.WATCH) {
            WatchGuidance guidance = watchGuidance.orElseGet(this::emptyWatchGuidance);
            return new DashboardDiagnosisMessage(
                    context.diagnosisId(),
                    context.detectedAt(),
                    context.reviewed(),
                    VehicleStatus.WATCH,
                    context.triggerType(),
                    context.jobId(),
                    primaryCause,
                    anomalyProbability,
                    blankToDefault(guidance.finalSummary(), "점검이 필요한 이상 징후가 감지되었습니다."),
                    evidence,
                    causes,
                    mapChecklist(guidance.checklist()),
                    new DiagnosisSolutionView(
                            primaryCause,
                            causes.isEmpty() ? anomalyProbability : causes.get(0).probability(),
                            blankToDefault(guidance.driverExplanation(), "주행 중 경고 징후를 확인하고 무리한 운행은 피해주세요."),
                            joinActions(guidance.recommendedActions()),
                            joinActions(guidance.recommendedActions()),
                            blankToDefault(guidance.estimatedCost(), "점검 후 견적 확인 필요"),
                            buildEvidenceTags(evidence, causes)
                    )
            );
        }

        return new DashboardDiagnosisMessage(
                context.diagnosisId(),
                context.detectedAt(),
                context.reviewed(),
                VehicleStatus.NORMAL,
                context.triggerType(),
                context.jobId(),
                "정상 주행 상태",
                anomalyProbability,
                "현재 수집된 기준값에서는 정상 범위입니다.",
                evidence,
                causes,
                List.of(),
                new DiagnosisSolutionView(
                        "정상 주행 상태",
                        anomalyProbability,
                        "현재와 같은 운행 상태를 유지하세요.",
                        "즉시 정비는 필요하지 않습니다.",
                        "정기 점검 주기에 맞춰 확인하세요.",
                        "즉시 정비 비용 없음",
                        List.of()
                )
        );
    }

    private List<DiagnosisCauseView> mapCauses(List<CauseCandidate> causeCandidates) {
        if (causeCandidates == null) {
            return List.of();
        }

        return causeCandidates.stream()
                .map(candidate -> new DiagnosisCauseView(
                        candidate.code(),
                        candidate.label(),
                        toPercentage(candidate.confidence())
                ))
                .sorted(Comparator.comparing(DiagnosisCauseView::probability).reversed())
                .toList();
    }

    private List<DiagnosisEvidenceView> mapEvidence(List<EvidenceItem> evidenceItems) {
        if (evidenceItems == null) {
            return List.of();
        }

        return evidenceItems.stream()
                .map(item -> new DiagnosisEvidenceView(
                        item.signalName(),
                        item.signalName(),
                        formatNumber(item.observedValue()),
                        item.baselineValue() == null ? null : "baseline " + formatNumber(item.baselineValue()),
                        item.deviation() == null
                                ? "기준값 비교 정보 없음"
                                : "기준 대비 편차 " + formatNumber(item.deviation())
                ))
                .toList();
    }

    private List<DiagnosisChecklistItemView> mapChecklist(List<String> checklist) {
        if (checklist == null) {
            return List.of();
        }

        return checklist.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(item -> new DiagnosisChecklistItemView(toKebab(item), item))
                .toList();
    }

    private int resolveAnomalyProbability(DiagnosisResult diagnosisResult) {
        if (diagnosisResult.confidence() != null) {
            return toPercentage(diagnosisResult.confidence());
        }
        if (diagnosisResult.anomalyScore() != null) {
            return toPercentage(diagnosisResult.anomalyScore());
        }
        return diagnosisResult.status() == VehicleStatus.WATCH ? 60 : 0;
    }

    private int toPercentage(Double value) {
        if (value == null) {
            return 0;
        }
        if (value <= 1.0) {
            return (int) Math.round(value * 100);
        }
        return (int) Math.round(value);
    }

    private String formatNumber(Double value) {
        if (value == null) {
            return "-";
        }
        return String.format("%.2f", value);
    }

    private String joinActions(List<String> actions) {
        if (actions == null || actions.isEmpty()) {
            return "정비 센터에 문의 후 확인하세요.";
        }
        return String.join(" / ", actions);
    }

    private List<String> buildEvidenceTags(List<DiagnosisEvidenceView> evidence, List<DiagnosisCauseView> causes) {
        if (!causes.isEmpty()) {
            return causes.stream().limit(3).map(DiagnosisCauseView::name).toList();
        }
        return evidence.stream().limit(3).map(DiagnosisEvidenceView::label).toList();
    }

    private String blankToDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private String toKebab(String value) {
        return value.toLowerCase()
                .replaceAll("[^a-z0-9가-힣]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    private WatchGuidance emptyWatchGuidance() {
        return new WatchGuidance(List.of(), "", List.of(), "", "");
    }
}
