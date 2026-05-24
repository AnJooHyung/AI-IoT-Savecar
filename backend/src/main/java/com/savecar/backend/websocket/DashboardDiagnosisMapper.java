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

/**
 * AI/stub 진단 결과를 dashboard 최종 표시 모델로 바꾸는 mapper다.
 *
 * <p>이 레이어에서 하는 일은 세 가지다.</p>
 *
 * <ul>
 *     <li>원인 후보와 증거 신호를 dashboard 전용 구조로 변환한다.</li>
 *     <li>scenario id, signal 이름, fallback 문구를 한국어로 정리한다.</li>
 *     <li>GPT 가이드가 없는 경우에도 dashboard가 바로 표시할 수 있는 기본 문구를 채운다.</li>
 * </ul>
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
                    blankToDefault(guidance.finalSummary(), "주의가 필요한 이상 징후가 감지되었습니다."),
                    evidence,
                    causes,
                    mapChecklist(guidance.checklist()),
                    new DiagnosisSolutionView(
                            primaryCause,
                            causes.isEmpty() ? anomalyProbability : causes.get(0).probability(),
                            blankToDefault(guidance.driverExplanation(), "과도한 가속을 피하고 차량 상태를 먼저 확인해 주세요."),
                            joinActions(guidance.recommendedActions(), "무리한 주행을 줄이고 점검 일정을 확인하세요."),
                            joinActions(guidance.recommendedActions(), "배기, 흡기, 냉각 계통 중심으로 우선 점검하세요."),
                            blankToDefault(guidance.estimatedCost(), "정비소 점검 후 비용 산정"),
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

    /**
     * 원인 후보는 simulator/AI 쪽 코드와 dashboard 표시 명칭이 다를 수 있으므로
     * 여기서 최종 사용자 문구로 정리한다.
     */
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

    /**
     * evidence는 dashboard의 "이상 근거" 카드에 그대로 보이므로
     * 신호 이름도 한국어로 바꿔서 전달한다.
     */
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
            case "DPF_BLOCKAGE" -> "DPF 막힘";
            case "EXHAUST_CATALYST_OVERHEAT", "EXHAUST_OVERHEAT" -> "배기/촉매 과열";
            case "COOLING_DEGRADATION" -> "냉각성능 저하";
            case "SMELL_EXHAUST" -> "매연/배기가스 냄새";
            case "SMELL_BURNING" -> "타는 냄새";
            case "SMELL_FUEL" -> "연료 냄새";
            case "NORMAL" -> "정상 주행 상태";
            default -> fallbackLabel == null || fallbackLabel.isBlank() ? "원인 후보" : fallbackLabel;
        };
    }

    private String localizeSignalLabel(String signalName) {
        String normalized = signalName == null ? "" : signalName.trim();
        return switch (normalized) {
            case "egrError" -> "EGR 오차";
            case "dpfBank1DeltaPressure" -> "DPF 차압";
            case "exhaustPressureBank1" -> "배기 압력";
            case "engineLoad" -> "엔진 부하";
            case "coolantTemp" -> "냉각수 온도";
            case "intakeAirTemp" -> "흡기 온도";
            case "fuelFlowRate" -> "연료 유량";
            case "throttlePosition" -> "스로틀 개도";
            case "intakeManifoldPressure" -> "흡기 매니폴드 압력";
            case "rpm" -> "RPM";
            case "speed" -> "속도";
            default -> normalized;
        };
    }

    private String normalizeScenarioKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }

        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("DPF") && (upper.contains("BLOCKAGE") || raw.contains("막힘"))) {
            return "DPF_BLOCKAGE";
        }
        if ((upper.contains("EXHAUST") && upper.contains("OVERHEAT")) || raw.contains("과열")) {
            return "EXHAUST_OVERHEAT";
        }
        if (upper.contains("COOLING") || raw.contains("냉각")) {
            return "COOLING_DEGRADATION";
        }
        if ((upper.contains("SMELL") && upper.contains("EXHAUST")) || raw.contains("매연") || raw.contains("배기가스")) {
            return "SMELL_EXHAUST";
        }
        if ((upper.contains("SMELL") && upper.contains("BURN")) || raw.contains("타는 냄새")) {
            return "SMELL_BURNING";
        }
        if ((upper.contains("SMELL") && upper.contains("FUEL")) || raw.contains("연료 냄새")) {
            return "SMELL_FUEL";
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
