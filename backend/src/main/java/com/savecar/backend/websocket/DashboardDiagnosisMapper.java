package com.savecar.backend.websocket;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class DashboardDiagnosisMapper {

    public DashboardDiagnosisMessage toDashboardDiagnosisMessage(
            DiagnosisResult diagnosisResult,
            Optional<WatchGuidance> watchGuidance,
            DiagnosisMessageContext context
    ) {
        List<DiagnosisCauseView> causes = mapCauses(diagnosisResult.causeCandidates());
        List<DiagnosisEvidenceView> evidence = mapEvidence(diagnosisResult.evidence());
        int headlineScore = resolveHeadlineScore(diagnosisResult, causes);

        if (diagnosisResult.status() == VehicleStatus.WATCH) {
            WatchGuidance guidance = watchGuidance.orElseGet(this::emptyWatchGuidance);
            DiagnosisCauseView primaryCause = causes.isEmpty() ? null : causes.getFirst();
            String primaryLabel = primaryCause == null ? "이상 감지" : primaryCause.name();
            String message = blankToDefault(guidance.driverExplanation(), blankToDefault(guidance.finalSummary(), "점검 우선순위를 확인해주세요."));
            List<DiagnosisChecklistItemView> checklist = mapChecklist(guidance.checklist(), causes);

            return new DashboardDiagnosisMessage(
                    context.diagnosisId(),
                    context.detectedAt(),
                    context.reviewed(),
                    VehicleStatus.WATCH,
                    context.triggerType(),
                    context.jobId(),
                    primaryLabel,
                    headlineScore,
                    message,
                    evidence,
                    causes,
                    checklist,
                    new DiagnosisSolutionView(
                            primaryLabel,
                            headlineScore,
                            message,
                            joinActions(guidance.recommendedActions(), "우선 차량 상태를 확인해 주세요."),
                            joinActions(guidance.recommendedActions(), "필요 시 정비소 점검을 권장합니다."),
                            blankToDefault(guidance.estimatedCost(), "점검 항목에 따라 비용이 달라질 수 있습니다."),
                            causes.stream().limit(3).map(DiagnosisCauseView::name).toList()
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
                headlineScore,
                "현재 수집된 기준값에서는 정상 범위입니다.",
                evidence,
                causes,
                List.of(),
                new DiagnosisSolutionView(
                        "정상 주행 상태",
                        headlineScore,
                        "현재 상태를 유지하면서 주기적으로 차량 상태를 확인해 주세요.",
                        "즉시 정비가 필요한 상태는 아닙니다.",
                        "정기 점검 주기에 맞춰 차량을 확인해 주세요.",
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
                        toDisplayScore(candidate.score(), candidate.priorityScore(), candidate.suspicionScore(), candidate.severityScore()),
                        candidate.rank(),
                        candidate.priorityScore(),
                        candidate.severityScore(),
                        candidate.suspicionScore(),
                        candidate.reason(),
                        candidate.evidence() == null ? List.of() : candidate.evidence(),
                        candidate.checkItems() == null ? List.of() : candidate.checkItems()
                ))
                .sorted(Comparator.comparingInt(cause -> cause.rank() == null ? Integer.MAX_VALUE : cause.rank()))
                .toList();
    }

    private List<DiagnosisEvidenceView> mapEvidence(List<EvidenceItem> evidenceItems) {
        if (evidenceItems == null) {
            return List.of();
        }
        return evidenceItems.stream()
                .map(item -> new DiagnosisEvidenceView(
                        item.signalName(),
                        localizeSignalLabel(item.signalName()),
                        formatNumber(item.observedValue()),
                        item.baselineValue() == null ? null : "기준값 " + formatNumber(item.baselineValue()),
                        item.deviation() == null
                                ? "기준값 비교 정보 없음"
                                : "기준 대비 차이 " + formatNumber(item.deviation())
                ))
                .toList();
    }

    private List<DiagnosisChecklistItemView> mapChecklist(
            List<String> checklist,
            List<DiagnosisCauseView> causes
    ) {
        List<String> items = checklist != null && !checklist.isEmpty()
                ? checklist
                : causes.stream().flatMap(cause -> cause.checkItems().stream()).distinct().toList();
        return items.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(item -> new DiagnosisChecklistItemView(toKebab(item), item))
                .toList();
    }

    private int resolveHeadlineScore(DiagnosisResult diagnosisResult, List<DiagnosisCauseView> causes) {
        if (!causes.isEmpty()) {
            return causes.getFirst().score();
        }
        if (diagnosisResult.anomalyScore() != null) {
            return (int) Math.round(diagnosisResult.anomalyScore() <= 1.0
                    ? diagnosisResult.anomalyScore() * 100
                    : diagnosisResult.anomalyScore());
        }
        return diagnosisResult.status() == VehicleStatus.WATCH ? 70 : 97;
    }

    private int toDisplayScore(Double score, Integer priorityScore, Integer suspicionScore, Integer severityScore) {
        if (priorityScore != null) {
            return priorityScore;
        }
        if (suspicionScore != null) {
            return suspicionScore;
        }
        if (severityScore != null) {
            return severityScore;
        }
        if (score == null) {
            return 0;
        }
        return (int) Math.round(score <= 1.0 ? score * 100 : score);
    }

    private String formatNumber(Double value) {
        if (value == null) {
            return "-";
        }
        return String.format(Locale.US, "%.2f", value);
    }

    private String joinActions(List<String> actions, String defaultValue) {
        if (actions == null || actions.isEmpty()) {
            return defaultValue;
        }
        return String.join(" / ", actions);
    }

    private String blankToDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private String toKebab(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9가-힣]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    private String localizeSignalLabel(String signalName) {
        String normalized = signalName == null ? "" : signalName.trim();
        return switch (normalized) {
            case "engineLoad", "EngineLoad(%)" -> "엔진 부하";
            case "engineCoolantTemperature", "coolantTemp", "EngineCoolantTemperature(°C)" -> "냉각수 온도";
            case "intakeAirTemp", "intakeAirTemperature", "IntakeAirTemperature(°C)" -> "흡기 온도";
            case "fuelFlowRate", "fuelFlowRatePerHour", "FuelFlowRate/Hour(l/hr)" -> "연료 유량";
            case "rpm", "engineRpm", "EngineRPM(RPM)" -> "엔진 RPM";
            case "speed", "speedObd", "Speed(OBD)(KM/h)" -> "차량 속도";
            case "TimingAdvance(°)" -> "점화 시기";
            case "TurboBoost&VacuumGauge(psi)" -> "터보 부스트";
            case "Voltage(OBDAdapter)(V)" -> "전압";
            default -> normalized;
        };
    }

    private WatchGuidance emptyWatchGuidance() {
        return new WatchGuidance(List.of(), "", List.of(), "", "");
    }
}
