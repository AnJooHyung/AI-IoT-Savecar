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
                    blankToDefault(guidance.finalSummary(), "주의가 필요한 이상 징후가 감지되었습니다."),
                    evidence,
                    causes,
                    mapChecklist(guidance.checklist()),
                    new DiagnosisSolutionView(
                            primaryCause,
                            causes.isEmpty() ? anomalyProbability : causes.get(0).probability(),
                            blankToDefault(guidance.driverExplanation(), "차량 상태를 먼저 확인해 주세요."),
                            joinActions(guidance.recommendedActions(), "과열 또는 냉각 이상 여부를 먼저 점검해 주세요."),
                            joinActions(guidance.recommendedActions(), "필요 시 가까운 정비소 방문을 권장합니다."),
                            blankToDefault(guidance.estimatedCost(), "점검 후 정비 비용이 달라질 수 있습니다."),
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
                        "현재 상태를 유지하면서 주기적으로 확인해 주세요.",
                        "즉시 정비가 필요한 상태는 아닙니다.",
                        "정기 점검 주기에 맞춰 확인해 주세요.",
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
                        localizeCauseLabel(candidate.code(), candidate.label()),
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
                        localizeSignalLabel(item.signalName()),
                        formatNumber(item.observedValue()),
                        item.baselineValue() == null ? null : "기준값 " + formatNumber(item.baselineValue()),
                        item.deviation() == null
                                ? "기준값 비교 정보 없음"
                                : "기준 대비 차이 " + formatNumber(item.deviation())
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
        return diagnosisResult.status() == VehicleStatus.WATCH ? 60 : 97;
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
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private String joinActions(List<String> actions, String defaultValue) {
        if (actions == null || actions.isEmpty()) {
            return defaultValue;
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
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9가-힣]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    private String localizeCauseLabel(String code, String fallbackLabel) {
        String normalized = normalizeScenarioKey(code == null || code.isBlank() ? fallbackLabel : code);
        return switch (normalized) {
            case "EXHAUST_CATALYST_OVERHEAT" -> "배기/촉매 과열";
            case "COOLING_DEGRADATION" -> "냉각 성능 저하";
            case "NORMAL" -> "정상 주행 상태";
            default -> fallbackLabel == null || fallbackLabel.isBlank() ? "원인 후보" : fallbackLabel;
        };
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

    private String normalizeScenarioKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }

        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ((upper.contains("EXHAUST") && (upper.contains("OVERHEAT") || upper.contains("CATALYST"))) || raw.contains("과열")) {
            return "EXHAUST_CATALYST_OVERHEAT";
        }
        if (upper.contains("COOLING") || raw.contains("냉각")) {
            return "COOLING_DEGRADATION";
        }
        if (upper.contains("NORMAL") || raw.contains("정상")) {
            return "NORMAL";
        }
        return upper;
    }

    private WatchGuidance emptyWatchGuidance() {
        return new WatchGuidance(List.of(), "", List.of(), "", "");
    }
}
