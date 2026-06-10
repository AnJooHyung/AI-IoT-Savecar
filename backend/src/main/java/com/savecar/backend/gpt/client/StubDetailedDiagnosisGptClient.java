package com.savecar.backend.gpt.client;

import com.savecar.backend.diagnosis.detail.DetailedDiagnosisFeatureCatalog;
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
        String topCode = request.rankedCauses().isEmpty() ? request.primaryScenarioCode() : request.rankedCauses().getFirst().code();
        String secondCode = request.rankedCauses().size() > 1 ? request.rankedCauses().get(1).code() : topCode;

        if (DetailedDiagnosisFeatureCatalog.EXHAUST.equals(request.primaryScenarioCode())) {
            return new DetailedDiagnosisGptStartResponse(List.of(
                    new DetailedDiagnosisGptQuestion(
                            "q1",
                            "가속하거나 언덕길을 오를 때 배기구 주변 열감이 강해지거나 타는 냄새가 난 적이 있나요?",
                            List.of("YES", "NO", "UNKNOWN"),
                            Map.of(
                                    "YES", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCode, 9, secondCode, 2),
                                            Map.of("TURBO_BOOST", 8.0, "FUEL_FLOW_RATE_HOUR", 8.0)
                                    ),
                                    "NO", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCode, -6),
                                            Map.of("TURBO_BOOST", -5.0)
                                    ),
                                    "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                            )
                    ),
                    new DetailedDiagnosisGptQuestion(
                            "q2",
                            "고부하 주행 뒤에 출력이 답답해지거나 RPM만 오르는 느낌이 있었나요?",
                            List.of("YES", "NO", "UNKNOWN"),
                            Map.of(
                                    "YES", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCode, 8, secondCode, 3),
                                            Map.of("ENGINE_RPM", 7.0, "ENGINE_LOAD", 6.0)
                                    ),
                                    "NO", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCode, -5),
                                            Map.of("ENGINE_LOAD", -4.0)
                                    ),
                                    "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                            )
                    ),
                    new DetailedDiagnosisGptQuestion(
                            "q3",
                            "배기구 주변에서 연기, 매연 증가, 뜨거운 냄새가 남는 것처럼 느낀 적이 있나요?",
                            List.of("YES", "NO", "UNKNOWN"),
                            Map.of(
                                    "YES", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCode, 8, secondCode, 1),
                                            Map.of("INTAKE_AIR_TEMPERATURE", 4.0, "FUEL_FLOW_RATE_HOUR", 5.0)
                                    ),
                                    "NO", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCode, -5),
                                            Map.of("INTAKE_AIR_TEMPERATURE", -3.0)
                                    ),
                                    "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                            )
                    )
            ));
        }

        return new DetailedDiagnosisGptStartResponse(List.of(
                new DetailedDiagnosisGptQuestion(
                        "q1",
                        "정차 중이나 저속 주행 중에 수온 경고등이 켜지거나 냉각수 온도가 빨리 올라간 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, 9, secondCode, 2),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", 9.0, "SPEED_OBD", 3.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, -6),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", -6.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q2",
                        "에어컨을 켰을 때 냉각팬 소리가 약하거나 팬이 잘 돌지 않는 것처럼 느낀 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, 8, secondCode, 3),
                                        Map.of("VOLTAGE", 8.0, "ENGINE_COOLANT_TEMPERATURE", 5.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, -5),
                                        Map.of("VOLTAGE", -5.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q3",
                        "냉각수 부족 흔적이나 바닥 누수, 정체 후 온도 상승이 있었나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, 8, secondCode, 1),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", 7.0, "ENGINE_RPM", 4.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCode, -5),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", -4.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                )
        ));
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        if (DetailedDiagnosisFeatureCatalog.EXHAUST.equals(request.primaryScenarioCode())) {
            return new DetailedDiagnosisGptFinalizeResponse(
                    "배기/촉매 과열 징후가 우선으로 보여 배기계와 촉매 주변 상태를 먼저 확인해야 합니다.",
                    "질문 답변과 현재 점수 변화를 보면 배기열과 고부하 반응이 배기/촉매 과열 쪽과 더 가깝습니다.",
                    List.of(
                            "즉시 확인: 배기구 주변 열감과 타는 냄새, 연기 여부를 확인하세요.",
                            "주행 중단 기준: 출력 저하가 심하거나 연기와 과열이 뚜렷하면 운행을 중단하세요.",
                            "직접 점검 순서: 배기구 주변 손상, 터보 호스 이탈, 흡기 누설 흔적을 먼저 확인하세요.",
                            "정비소 요청: 촉매·배기 라인 막힘, 배기 온도, 터보 부스트 이상을 우선 점검해 달라고 요청하세요.",
                            "전달할 로그: 연료 유량, 엔진 부하, 엔진 RPM, 터보 부스트, 차량 속도 변화를 전달하세요."
                    ),
                    "점검 범위에 따라 약 20만~80만원 이상까지 차이가 날 수 있습니다."
            );
        }

        return new DetailedDiagnosisGptFinalizeResponse(
                "냉각 성능 저하 징후가 우선으로 보여 냉각계 순환과 팬 동작을 먼저 확인해야 합니다.",
                "질문 답변과 현재 점수 변화를 보면 냉각수 온도와 팬·전압 반응이 냉각 성능 저하 쪽과 더 가깝습니다.",
                List.of(
                        "즉시 확인: 수온 경고등, 냉각수 부족 흔적, 바닥 누수 흔적을 먼저 확인하세요.",
                        "주행 중단 기준: 수온이 계속 오르거나 팬이 돌지 않으면 더 주행하지 말고 시동을 끄세요.",
                        "직접 점검 순서: 냉각수 양, 라디에이터 주변 누수, 냉각팬 작동 여부를 차례로 확인하세요.",
                        "정비소 요청: 냉각팬 모터, 서모스탯, 라디에이터 순환, 전압 저하 여부를 우선 점검해 달라고 요청하세요.",
                        "전달할 로그: 냉각수 온도, 전압, 엔진 RPM, 차량 속도, 엔진 부하 변화를 전달하세요."
                ),
                "점검 범위에 따라 약 15만~70만원 이상까지 차이가 날 수 있습니다."
        );
    }
}
