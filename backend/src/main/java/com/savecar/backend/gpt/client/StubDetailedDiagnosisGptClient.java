package com.savecar.backend.gpt.client;

import com.savecar.backend.diagnosis.detail.DetailedDiagnosisFeatureCatalog;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeResponse;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptQuestion;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartResponse;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression("'${savecar.gpt.mode:stub}' != 'remote'")
public class StubDetailedDiagnosisGptClient implements DetailedDiagnosisGptClient {

    @Override
    public DetailedDiagnosisGptStartResponse startSession(DetailedDiagnosisGptStartRequest request) {
        return new DetailedDiagnosisGptStartResponse(List.of(
                new DetailedDiagnosisGptQuestion(
                        "q1",
                        "계기판에 냉각수온 경고가 켜져 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", Map.of(
                                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 0.12,
                                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 0.08
                                ),
                                "NO", Map.of(
                                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, -0.06,
                                        DetailedDiagnosisFeatureCatalog.VOLTAGE, -0.04
                                ),
                                "UNKNOWN", Map.of()
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q2",
                        "주행 중 차량 출력이 평소보다 둔하게 느껴졌나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", Map.of(
                                        DetailedDiagnosisFeatureCatalog.ENGINE_LOAD, 0.10,
                                        DetailedDiagnosisFeatureCatalog.ENGINE_RPM, 0.06,
                                        DetailedDiagnosisFeatureCatalog.FUEL_FLOW_RATE_HOUR, 0.06
                                ),
                                "NO", Map.of(
                                        DetailedDiagnosisFeatureCatalog.ENGINE_LOAD, -0.04,
                                        DetailedDiagnosisFeatureCatalog.ENGINE_RPM, -0.03
                                ),
                                "UNKNOWN", Map.of()
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q3",
                        "열기나 배기 쪽 뜨거운 냄새가 평소보다 강하게 느껴졌나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", Map.of(
                                        DetailedDiagnosisFeatureCatalog.TIMING_ADVANCE, 0.12,
                                        DetailedDiagnosisFeatureCatalog.TURBO_BOOST, 0.10,
                                        DetailedDiagnosisFeatureCatalog.FUEL_FLOW_RATE_HOUR, 0.08
                                ),
                                "NO", Map.of(
                                        DetailedDiagnosisFeatureCatalog.TIMING_ADVANCE, -0.06,
                                        DetailedDiagnosisFeatureCatalog.TURBO_BOOST, -0.05,
                                        DetailedDiagnosisFeatureCatalog.FUEL_FLOW_RATE_HOUR, -0.04
                                ),
                                "UNKNOWN", Map.of()
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q4",
                        "라이트 밝기 저하나 전기 장치 반응 지연이 있었나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", Map.of(
                                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 0.16,
                                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 0.05
                                ),
                                "NO", Map.of(
                                        DetailedDiagnosisFeatureCatalog.VOLTAGE, -0.08
                                ),
                                "UNKNOWN", Map.of()
                        )
                )
        ));
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        String topScenario = request.scenarioCandidates().isEmpty()
                ? DetailedDiagnosisFeatureCatalog.COOLING
                : request.scenarioCandidates().get(0).code();
        return switch (topScenario) {
            case DetailedDiagnosisFeatureCatalog.EXHAUST -> new DetailedDiagnosisGptFinalizeResponse(
                    "배기/촉매 과열 가능성이 높습니다.",
                    "점화 시기, 터보 부스트, 연료 유량 관련 이상 징후가 함께 확인되었습니다.",
                    List.of(
                            "고열 경고가 반복되면 즉시 주행을 줄이고 점검을 받으세요.",
                            "배기 계통과 센서 상태를 우선 점검하세요."
                    ),
                    "배기/촉매 계통 점검 기준 약 20만~60만원"
            );
            case DetailedDiagnosisFeatureCatalog.COOLING -> new DetailedDiagnosisGptFinalizeResponse(
                    "냉각 성능 저하 가능성이 높습니다.",
                    "냉각수 온도와 전압 관련 징후가 함께 나타나 냉각 계통 점검이 필요합니다.",
                    List.of(
                            "냉각수 잔량과 누수 여부를 먼저 확인하세요.",
                            "고온 경고가 반복되면 즉시 정비소 점검을 받으세요."
                    ),
                    "냉각 계통 점검 기준 약 10만~40만원"
            );
            default -> new DetailedDiagnosisGptFinalizeResponse(
                    "추가 점검이 필요합니다.",
                    "수집된 정보만으로는 원인 확정이 어렵습니다.",
                    List.of("정비소에서 추가 점검을 권장합니다."),
                    "점검 항목에 따라 비용이 달라질 수 있습니다."
            );
        };
    }
}
