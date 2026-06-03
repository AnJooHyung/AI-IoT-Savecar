package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.AutoDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.GptRankedCause;
import com.savecar.backend.gpt.dto.ManualDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression("'${savecar.gpt.mode:stub}' != 'remote'")
public class StubStructuredDiagnosisGptClient implements StructuredDiagnosisGptClient {

    @Override
    public StructuredDiagnosisGptResponse createAutoDiagnosis(AutoDiagnosisGptRequest request) {
        boolean coolingFirst = request.problemFeatures().stream()
                .anyMatch(feature -> feature != null && feature.toLowerCase().contains("voltage"));

        return coolingFirst
                ? new StructuredDiagnosisGptResponse(
                        "AUTO_DIAGNOSIS",
                        "WATCH",
                        null,
                        "냉각 계통과 배기 계통 중 냉각 계통을 우선 점검하는 것이 좋습니다.",
                        List.of(
                                new GptRankedCause(
                                        1,
                                        "냉각 성능 저하",
                                        84,
                                        79,
                                        null,
                                        "냉각수 온도와 전압 관련 이상 징후가 함께 관찰되었습니다.",
                                        List.of("냉각수 온도 상승", "전압 이상"),
                                        List.of(
                                                "냉각수 잔량과 누수 여부를 먼저 확인하세요.",
                                                "냉각팬 작동 여부와 라디에이터 상태를 확인하세요.",
                                                "고온 경고등이 점등되는지 다시 확인하세요.",
                                                "정비소에서 냉각계 압력 테스트를 요청하세요."
                                        )
                                ),
                                new GptRankedCause(
                                        2,
                                        "배기/촉매 과열",
                                        67,
                                        61,
                                        null,
                                        "배기계 쪽에서도 보조적인 과열 징후가 함께 관찰되었습니다.",
                                        List.of("배기계 온도 상승"),
                                        List.of(
                                                "배기구 주변 열감과 냄새를 확인하세요.",
                                                "배기계 누설 또는 막힘 여부를 함께 점검하세요."
                                        )
                                )
                        ),
                        List.of(
                                "즉시 급가속을 피하고 차량 부하를 낮추세요.",
                                "계기판 경고등과 냉각수 온도 변화를 함께 확인하세요.",
                                "냄새, 연기, 출력 저하가 있는지 함께 기록하세요.",
                                "증상이 반복되면 가까운 정비소에서 점검을 받으세요.",
                                "고온 경고가 심해지면 운행을 중단하고 견인을 고려하세요."
                        ),
                        true,
                        "이 결과는 AI 모델 결과와 구조화된 해석을 기반으로 한 보조 진단입니다."
                )
                : new StructuredDiagnosisGptResponse(
                        "AUTO_DIAGNOSIS",
                        "WATCH",
                        null,
                        "배기 계통과 냉각 계통 중 배기 계통을 우선 점검하는 것이 좋습니다.",
                        List.of(
                                new GptRankedCause(
                                        1,
                                        "배기/촉매 과열",
                                        85,
                                        80,
                                        null,
                                        "배기계 온도 상승과 연료 유량 증가가 함께 관찰되었습니다.",
                                        List.of("배기계 온도 상승", "연료 유량 증가"),
                                        List.of(
                                                "배기구 주변 열감과 타는 냄새를 먼저 확인하세요.",
                                                "가속 시 출력 저하 여부를 함께 확인하세요.",
                                                "정비소에서 촉매 또는 DPF 과열 여부를 점검받으세요.",
                                                "연료 계통과 터보 계통도 함께 점검받으세요."
                                        )
                                ),
                                new GptRankedCause(
                                        2,
                                        "냉각 성능 저하",
                                        64,
                                        58,
                                        null,
                                        "냉각계 쪽에서도 보조 징후가 일부 관찰되었습니다.",
                                        List.of("냉각수 온도 상승"),
                                        List.of(
                                                "냉각수 경고등과 팬 작동 상태를 확인하세요.",
                                                "냉각수 누수 여부를 함께 확인하세요."
                                        )
                                )
                        ),
                        List.of(
                                "즉시 급가속을 피하고 차량 부하를 낮추세요.",
                                "타는 냄새, 연기, 하부 열감이 있는지 확인하세요.",
                                "가속 시 RPM 상승과 실제 출력 반응을 함께 기록하세요.",
                                "증상이 반복되면 정비소에서 배기계 점검을 받으세요.",
                                "심한 열감이나 연기가 보이면 운행을 중단하고 견인을 요청하세요."
                        ),
                        true,
                        "이 결과는 AI 모델 결과와 구조화된 해석을 기반으로 한 보조 진단입니다."
                );
    }

    @Override
    public StructuredDiagnosisGptResponse createManualDiagnosis(ManualDiagnosisGptRequest request) {
        return new StructuredDiagnosisGptResponse(
                "MANUAL_CHECK",
                "MANUAL_CHECK",
                request.userSymptom(),
                "입력한 체감 증상을 기준으로 우선 점검할 항목을 정리했습니다.",
                List.of(
                        new GptRankedCause(
                                1,
                                "배기/촉매 과열",
                                null,
                                null,
                                83,
                                "타는 냄새와 열감은 배기계 과열에서 자주 나타나는 증상입니다.",
                                List.of("타는 냄새", "과도한 열감"),
                                List.of(
                                        "배기구 주변 열감과 냄새를 먼저 확인하세요.",
                                        "출력 저하가 함께 나타나는지 확인하세요.",
                                        "정비소에서 배기계 과열 여부를 점검받으세요."
                                )
                        ),
                        new GptRankedCause(
                                2,
                                "엔진/차체 진동 관련 이상",
                                null,
                                null,
                                72,
                                "차체 진동이 함께 있다면 엔진 마운트 또는 회전계통 점검이 필요할 수 있습니다.",
                                List.of("차체 진동"),
                                List.of(
                                        "정차 중 진동이 유지되는지 확인하세요.",
                                        "가속 시 진동이 커지는지 확인하세요.",
                                        "정비소에서 엔진 마운트와 회전계통 점검을 요청하세요."
                                )
                        )
                ),
                List.of(
                        "증상이 반복되면 즉시 안전한 곳에 정차하세요.",
                        "냄새, 진동, 출력 저하가 심해지는 상황을 기록하세요.",
                        "경고등이 함께 켜지는지 확인하세요.",
                        "증상이 심해지면 정비소 점검 또는 견인을 우선 고려하세요."
                ),
                true,
                "이 결과는 사용자가 입력한 체감 증상을 기반으로 한 보조 진단입니다."
        );
    }
}
