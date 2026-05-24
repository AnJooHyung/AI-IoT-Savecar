package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression("'${savecar.gpt.mode:stub}' != 'remote'")
/**
 * 실제 OpenAI 호출 전까지 사용하는 local stub 구현이다.
 *
 * <p>현재 목적은 gpt-5-mini를 붙였을 때의 출력 구조를 미리 고정하는 것이다.
 * 따라서 checklist는 "증상을 다시 느끼는지"보다 "정차 후 사용자가 직접 안전하게 확인할 수 있는 질문" 중심으로 만든다.</p>
 */
public class StubGptClient implements GptClient {

    @Override
    public WatchGuidance requestWatchGuidance(GptGuidanceRequest request) {
        String scenarioKey = normalizeScenarioKey(request.aiDiagnosisRequest().scenarioId());
        return new WatchGuidance(
                buildChecklist(scenarioKey),
                buildDriverExplanation(scenarioKey),
                buildRecommendedActions(scenarioKey),
                buildEstimatedCost(scenarioKey),
                buildSummary(scenarioKey)
        );
    }

    private List<String> buildChecklist(String scenarioKey) {
        return switch (scenarioKey) {
            case "DPF_BLOCKAGE" -> List.of(
                    "계기판에 엔진 또는 배출가스 관련 경고등이 켜져 있나요?",
                    "정차 후 차량 뒤쪽에서 배기가스 냄새가 강하게 확인되나요?",
                    "배기구 주변에 평소보다 검은 그을음이 많이 보이나요?",
                    "시동을 다시 걸었을 때 공회전이 평소보다 거칠게 느껴지나요?"
            );
            case "EXHAUST_CATALYST_OVERHEAT" -> List.of(
                    "정차 후 차량 외부에서 타는 냄새가 계속 확인되나요?",
                    "보닛을 열었을 때 열기가 평소보다 강하게 느껴지나요?",
                    "엔진룸 주변에 연기나 비정상적인 냄새가 보이나요?",
                    "계기판에 온도 관련 경고가 켜져 있거나 평소보다 높게 보이나요?"
            );
            case "COOLING_DEGRADATION" -> List.of(
                    "계기판에 냉각수 온도 경고등이나 고온 경고가 켜져 있나요?",
                    "보닛을 열었을 때 냉각수 보조탱크의 양이 MIN 이하로 보이나요?",
                    "정차 상태에서도 냉각팬 소리가 계속 크게 들리나요?",
                    "엔진룸 주변에서 냉각수 냄새나 수증기처럼 보이는 것이 있나요?"
            );
            default -> List.of(
                    "계기판 경고등이 켜져 있는지 확인해 주세요.",
                    "정차 후 차량 주변에서 평소와 다른 냄새나 연기가 보이는지 확인해 주세요.",
                    "시동을 다시 걸었을 때 같은 이상이 바로 반복되는지 확인해 주세요."
            );
        };
    }

    private String buildDriverExplanation(String scenarioKey) {
        return switch (scenarioKey) {
            case "DPF_BLOCKAGE" -> "배출 계통에 이상 징후가 감지되었습니다. 정차 후 계기판과 배기구 주변을 먼저 확인해 주세요.";
            case "EXHAUST_CATALYST_OVERHEAT" -> "배기 또는 촉매 계통의 과열 징후가 감지되었습니다. 열기와 냄새 여부를 안전하게 확인해 주세요.";
            case "COOLING_DEGRADATION" -> "냉각 계통 성능 저하 징후가 감지되었습니다. 냉각수 레벨과 온도 경고 표시를 먼저 확인해 주세요.";
            default -> "차량 상태 확인이 필요합니다. 정차 후 계기판 경고와 차량 주변 상태를 먼저 확인해 주세요.";
        };
    }

    private List<String> buildRecommendedActions(String scenarioKey) {
        return switch (scenarioKey) {
            case "DPF_BLOCKAGE" -> List.of(
                    "급가속과 장거리 주행은 피하고 가까운 점검 일정을 확인하세요.",
                    "배기구 주변 상태와 경고등 유무를 사진으로 남기면 정비 시 도움이 됩니다."
            );
            case "EXHAUST_CATALYST_OVERHEAT" -> List.of(
                    "차량을 정차한 뒤 주변 열기와 냄새를 확인하고 무리한 재가속은 피하세요.",
                    "연기나 강한 타는 냄새가 계속되면 즉시 운행을 중단하세요."
            );
            case "COOLING_DEGRADATION" -> List.of(
                    "정차 상태에서 냉각수 경고와 팬 작동 여부를 먼저 확인하세요.",
                    "고온 경고가 반복되면 즉시 주행을 줄이고 점검을 예약하세요."
            );
            default -> List.of(
                    "계기판 경고와 차량 주변 상태를 먼저 확인하세요."
            );
        };
    }

    private String buildEstimatedCost(String scenarioKey) {
        return switch (scenarioKey) {
            case "DPF_BLOCKAGE" -> "점검 및 경정비 예상 비용 15만~45만원";
            case "EXHAUST_CATALYST_OVERHEAT" -> "점검 및 경정비 예상 비용 20만~60만원";
            case "COOLING_DEGRADATION" -> "점검 및 냉각 계통 정비 예상 비용 10만~40만원";
            default -> "정비소 점검 후 비용 산정";
        };
    }

    private String buildSummary(String scenarioKey) {
        return switch (scenarioKey) {
            case "DPF_BLOCKAGE" -> "DPF 막힘 가능성이 있어 배출 계통과 경고등 상태를 먼저 확인하는 것이 좋습니다.";
            case "EXHAUST_CATALYST_OVERHEAT" -> "배기/촉매 과열 가능성이 있어 열기, 냄새, 연기 여부를 우선 확인해야 합니다.";
            case "COOLING_DEGRADATION" -> "냉각 성능 저하 가능성이 있어 온도 경고와 냉각수 상태를 먼저 확인해야 합니다.";
            default -> "현재 차량 상태 확인이 필요합니다.";
        };
    }

    private String normalizeScenarioKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }

        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("DPF")) {
            return "DPF_BLOCKAGE";
        }
        if (upper.contains("EXHAUST") && (upper.contains("OVERHEAT") || upper.contains("CATALYST"))) {
            return "EXHAUST_CATALYST_OVERHEAT";
        }
        if (upper.contains("COOLING")) {
            return "COOLING_DEGRADATION";
        }
        return upper;
    }
}
