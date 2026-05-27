package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression("'${savecar.gpt.mode:stub}' != 'remote'")
public class StubGptClient implements GptClient {

    @Override
    public WatchGuidance requestWatchGuidance(GptGuidanceRequest request) {
        String scenarioKey = resolveScenarioKey(request);
        return new WatchGuidance(
                buildChecklist(scenarioKey),
                buildDriverExplanation(scenarioKey),
                buildRecommendedActions(scenarioKey),
                buildEstimatedCost(scenarioKey),
                buildSummary(scenarioKey)
        );
    }

    private String resolveScenarioKey(GptGuidanceRequest request) {
        if (request.diagnosisResult() != null
                && request.diagnosisResult().causeCandidates() != null
                && !request.diagnosisResult().causeCandidates().isEmpty()) {
            return normalizeScenarioKey(request.diagnosisResult().causeCandidates().get(0).code());
        }
        return normalizeScenarioKey(request.aiDiagnosisRequest().scenarioId());
    }

    private List<String> buildChecklist(String scenarioKey) {
        return switch (scenarioKey) {
            case "EXHAUST_CATALYST_OVERHEAT" -> List.of(
                    "계기판에 엔진 또는 배출가스 관련 경고등이 켜져 있나요?",
                    "정차 상태에서 배기구 주변 열기나 타는 냄새가 평소보다 강한가요?",
                    "주행 직후 엔진룸에서 열기가 비정상적으로 오래 남아 있나요?",
                    "가속 시 배기 관련 이상 반응이 함께 느껴지나요?"
            );
            case "COOLING_DEGRADATION" -> List.of(
                    "계기판에 냉각수 온도 또는 고온 경고가 표시되나요?",
                    "보조탱크 냉각수 수위가 평소보다 낮아 보이나요?",
                    "정차 상태에서도 냉각팬이 평소보다 오래 동작하나요?",
                    "주행 후 엔진룸 쪽에서 열이 쉽게 식지 않나요?"
            );
            default -> List.of(
                    "계기판 경고등이 켜져 있는지 확인해 주세요.",
                    "정차 후 차량 주변의 냄새나 열기 변화를 확인해 주세요.",
                    "재시동 후에도 같은 이상이 반복되는지 확인해 주세요."
            );
        };
    }

    private String buildDriverExplanation(String scenarioKey) {
        return switch (scenarioKey) {
            case "EXHAUST_CATALYST_OVERHEAT" -> "배기 또는 촉매 계통 과열 징후가 감지되었습니다. 정차 후 열기와 냄새 여부를 먼저 확인해 주세요.";
            case "COOLING_DEGRADATION" -> "냉각 성능 저하 징후가 감지되었습니다. 냉각수 온도 경고와 냉각팬 동작 상태를 먼저 확인해 주세요.";
            default -> "차량 상태 확인이 필요합니다. 정차 후 계기판과 차량 주변 상태를 먼저 확인해 주세요.";
        };
    }

    private List<String> buildRecommendedActions(String scenarioKey) {
        return switch (scenarioKey) {
            case "EXHAUST_CATALYST_OVERHEAT" -> List.of(
                    "고부하 주행을 피하고 잠시 공회전 또는 정차 후 상태를 확인해 주세요.",
                    "타는 냄새나 과도한 열기가 계속되면 즉시 점검을 받아 주세요."
            );
            case "COOLING_DEGRADATION" -> List.of(
                    "냉각수 경고와 보조탱크 상태를 우선 확인해 주세요.",
                    "고온 경고가 반복되면 주행을 줄이고 가까운 정비소를 방문해 주세요."
            );
            default -> List.of("차량 상태를 먼저 확인하고 필요 시 점검을 진행해 주세요.");
        };
    }

    private String buildEstimatedCost(String scenarioKey) {
        return switch (scenarioKey) {
            case "EXHAUST_CATALYST_OVERHEAT" -> "점검 및 배기 계통 경정비 예상 비용 20만~60만원";
            case "COOLING_DEGRADATION" -> "점검 및 냉각 계통 정비 예상 비용 10만~40만원";
            default -> "점검 후 정비 항목에 따라 비용이 달라질 수 있습니다.";
        };
    }

    private String buildSummary(String scenarioKey) {
        return switch (scenarioKey) {
            case "EXHAUST_CATALYST_OVERHEAT" -> "배기/촉매 과열 가능성이 있어 열기, 냄새, 배기 관련 경고를 우선 확인하는 것이 좋습니다.";
            case "COOLING_DEGRADATION" -> "냉각 성능 저하 가능성이 있어 냉각수 온도 경고와 냉각팬 상태를 우선 확인하는 것이 좋습니다.";
            default -> "차량 상태 확인이 필요합니다.";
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
}
