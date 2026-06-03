package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.DetailedDiagnosisGptAnswerEffect;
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
        String topCode = request.rankedCauses().isEmpty() ? "cooling-degradation" : request.rankedCauses().getFirst().code();
        String secondCode = request.rankedCauses().size() > 1 ? request.rankedCauses().get(1).code() : topCode;

        return new DetailedDiagnosisGptStartResponse(List.of(
                new DetailedDiagnosisGptQuestion(
                        "q1",
                        "계기판에 냉각수 온도 경고등이 켜지거나 수온이 평소보다 높게 올라간 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, 8, secondCode, 2),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", 12.0, "VOLTAGE", 6.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, -6, secondCode, 1),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", -8.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q2",
                        "가속할 때 출력이 둔하거나 엔진 회전수(RPM)가 평소와 다르게 치솟는 느낌이 있었나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, 7, secondCode, 3),
                                        Map.of("ENGINE_LOAD", 9.0, "ENGINE_RPM", 6.0, "FUEL_FLOW_RATE_HOUR", 5.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, -4),
                                        Map.of("ENGINE_LOAD", -6.0, "ENGINE_RPM", -4.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q3",
                        "차량 앞쪽이나 하부에서 열감이 강하게 느껴지거나 타는 냄새가 난 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, 6, secondCode, 4),
                                        Map.of("TURBO_BOOST", 8.0, "FUEL_FLOW_RATE_HOUR", 6.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, -5),
                                        Map.of("TURBO_BOOST", -6.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                )
        ));
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        String label = request.rankedCauses().isEmpty() ? "추가 점검 필요" : request.rankedCauses().getFirst().label();
        return new DetailedDiagnosisGptFinalizeResponse(
                label + "를 우선 확인하는 것이 좋습니다.",
                "질문 응답과 현재 점수 변화를 기준으로 우선 점검 대상을 정리했습니다.",
                List.of(
                        "즉시 확인: 계기판 경고등 점등 여부와 냄새, 연기, 과열 징후를 먼저 확인하세요.",
                        "주행 확인: 증상이 언제 발생하는지, 가속 시 출력 저하나 RPM 변화가 있는지 기록하세요.",
                        "냉각계 점검: 냉각수 잔량, 라디에이터 팬 동작, 누수 흔적을 점검하세요.",
                        "흡기·배기 점검: 터보 호스, 배기계 연결부, 막힘 또는 누설 여부를 확인하세요.",
                        "정비소 점검: 반복되면 센서 로그와 함께 전문 정비소 점검을 받으세요."
                ),
                "점검 범위와 부품 상태에 따라 비용이 달라질 수 있습니다."
        );
    }
}
