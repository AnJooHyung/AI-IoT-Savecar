package com.savecar.backend.gpt;

import com.savecar.backend.diagnosis.detail.DetailedDiagnosisFeatureCatalog;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisScenarioProfile;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.gpt.client.DetailedDiagnosisGptClient;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptAnswerEffect;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeResponse;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptQuestion;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartResponse;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class DefaultDetailedDiagnosisGptService implements DetailedDiagnosisGptService {

    private static final Logger log = LoggerFactory.getLogger(DefaultDetailedDiagnosisGptService.class);

    private final DetailedDiagnosisGptClient detailedDiagnosisGptClient;

    public DefaultDetailedDiagnosisGptService(DetailedDiagnosisGptClient detailedDiagnosisGptClient) {
        this.detailedDiagnosisGptClient = detailedDiagnosisGptClient;
    }

    @Override
    public DetailedDiagnosisGptStartResponse startSession(DetailedDiagnosisGptStartRequest request) {
        try {
            DetailedDiagnosisGptStartResponse response = detailedDiagnosisGptClient.startSession(request);
            if (isStartResponseCompatible(request, response)) {
                return response;
            }
            log.warn("Detailed diagnosis GPT start response mixed scenarios. Falling back to scenario-specific question set.");
            return fallbackStartSession(request);
        } catch (RuntimeException exception) {
            log.warn("Detailed diagnosis GPT start failed. Falling back to default question set.", exception);
            return fallbackStartSession(request);
        }
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        try {
            DetailedDiagnosisGptFinalizeResponse response = detailedDiagnosisGptClient.finalizeSession(request);
            if (isFinalizeResponseCompatible(request, response)) {
                return response;
            }
            log.warn("Detailed diagnosis GPT finalize response mixed scenarios or lacked actionability. Falling back to scenario-specific summary.");
            return fallbackFinalizeSession(request);
        } catch (RuntimeException exception) {
            log.warn("Detailed diagnosis GPT finalize failed. Falling back to default summary.", exception);
            return fallbackFinalizeSession(request);
        }
    }

    private boolean isStartResponseCompatible(
            DetailedDiagnosisGptStartRequest request,
            DetailedDiagnosisGptStartResponse response
    ) {
        if (response == null || response.questions() == null || response.questions().size() != 3) {
            return false;
        }

        DetailedDiagnosisScenarioProfile profile = DetailedDiagnosisScenarioProfile.fromRaw(
                request.primaryScenarioCode(),
                request.primaryScenarioLabel()
        );

        int requiredKeywordCount = 0;
        for (DetailedDiagnosisGptQuestion question : response.questions()) {
            if (question.text() == null || question.text().isBlank()) {
                return false;
            }
            if (profile.containsForbiddenKeyword(question.text())) {
                return false;
            }
            requiredKeywordCount += profile.countRequiredKeywords(question.text());
        }
        return requiredKeywordCount >= 2;
    }

    private boolean isFinalizeResponseCompatible(
            DetailedDiagnosisGptFinalizeRequest request,
            DetailedDiagnosisGptFinalizeResponse response
    ) {
        if (response == null
                || response.finalSummary() == null || response.finalSummary().isBlank()
                || response.driverExplanation() == null || response.driverExplanation().isBlank()
                || response.recommendedActions() == null || response.recommendedActions().size() < 4
                || response.estimatedCost() == null || response.estimatedCost().isBlank()) {
            return false;
        }

        DetailedDiagnosisScenarioProfile profile = DetailedDiagnosisScenarioProfile.fromRaw(
                request.primaryScenarioCode(),
                request.primaryScenarioLabel()
        );
        String combined = response.finalSummary()
                + " "
                + response.driverExplanation()
                + " "
                + String.join(" ", response.recommendedActions());

        return !profile.containsForbiddenKeyword(combined) && profile.countRequiredKeywords(combined) >= 2;
    }

    private DetailedDiagnosisGptStartResponse fallbackStartSession(DetailedDiagnosisGptStartRequest request) {
        DetailedDiagnosisScenarioProfile profile = DetailedDiagnosisScenarioProfile.fromRaw(
                request.primaryScenarioCode(),
                request.primaryScenarioLabel()
        );
        String topCauseCode = topCauseCode(request.rankedCauses(), request.primaryScenarioCode());
        String secondCauseCode = secondCauseCode(request.rankedCauses(), topCauseCode);

        if (DetailedDiagnosisFeatureCatalog.EXHAUST.equals(profile.normalizedCode())) {
            return new DetailedDiagnosisGptStartResponse(List.of(
                    new DetailedDiagnosisGptQuestion(
                            "q1",
                            "가속하거나 언덕길을 오를 때 배기구 쪽 열감이 평소보다 강하거나 타는 냄새가 난 적이 있나요?",
                            List.of("YES", "NO", "UNKNOWN"),
                            Map.of(
                                    "YES", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCauseCode, 10, secondCauseCode, 2),
                                            Map.of("TURBO_BOOST", 8.0, "FUEL_FLOW_RATE_HOUR", 8.0, "ENGINE_LOAD", 6.0)
                                    ),
                                    "NO", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCauseCode, -7, secondCauseCode, 2),
                                            Map.of("TURBO_BOOST", -6.0, "FUEL_FLOW_RATE_HOUR", -6.0)
                                    ),
                                    "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                            )
                    ),
                    new DetailedDiagnosisGptQuestion(
                            "q2",
                            "고속 주행이나 급가속 뒤에 출력이 답답해지거나 RPM만 오르고 차가 잘 안 나가는 느낌이 있었나요?",
                            List.of("YES", "NO", "UNKNOWN"),
                            Map.of(
                                    "YES", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCauseCode, 8, secondCauseCode, 3),
                                            Map.of("ENGINE_RPM", 7.0, "ENGINE_LOAD", 7.0, "SPEED_OBD", 4.0)
                                    ),
                                    "NO", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCauseCode, -5),
                                            Map.of("ENGINE_RPM", -4.0, "ENGINE_LOAD", -4.0)
                                    ),
                                    "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                            )
                    ),
                    new DetailedDiagnosisGptQuestion(
                            "q3",
                            "배기구 주변에 연기, 매연 증가, 또는 평소보다 뜨거운 냄새가 남아 있는 것처럼 느낀 적이 있나요?",
                            List.of("YES", "NO", "UNKNOWN"),
                            Map.of(
                                    "YES", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCauseCode, 9, secondCauseCode, 1),
                                            Map.of("INTAKE_AIR_TEMPERATURE", 4.0, "FUEL_FLOW_RATE_HOUR", 6.0)
                                    ),
                                    "NO", new DetailedDiagnosisGptAnswerEffect(
                                            Map.of(topCauseCode, -6),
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
                        "정차 중이거나 저속 주행 중에 수온 경고등이 켜지거나 냉각수 온도가 빨리 올라간 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, 10, secondCauseCode, 2),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", 10.0, "SPEED_OBD", 3.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, -7, secondCauseCode, 2),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", -7.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q2",
                        "에어컨을 켰을 때 냉각팬 소리가 약하거나, 팬이 잘 돌지 않는 것처럼 느낀 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, 8, secondCauseCode, 3),
                                        Map.of("VOLTAGE", 9.0, "ENGINE_COOLANT_TEMPERATURE", 6.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, -5),
                                        Map.of("VOLTAGE", -6.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q3",
                        "냉각수 부족 흔적, 바닥 누수, 또는 장시간 정체 후 온도가 더 오르는 현상이 있었나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, 9, secondCauseCode, 1),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", 8.0, "ENGINE_RPM", 4.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, -6),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", -5.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                )
        ));
    }

    private DetailedDiagnosisGptFinalizeResponse fallbackFinalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        DetailedDiagnosisScenarioProfile profile = DetailedDiagnosisScenarioProfile.fromRaw(
                request.primaryScenarioCode(),
                request.primaryScenarioLabel()
        );
        CauseCandidate topCause = request.rankedCauses().stream()
                .filter(cause -> DetailedDiagnosisFeatureCatalog.normalizeScenarioCode(cause.code()).equals(profile.normalizedCode()))
                .findFirst()
                .orElseGet(() -> request.rankedCauses().isEmpty() ? null : request.rankedCauses().getFirst());
        String label = topCause == null ? profile.label() : topCause.label();

        if (DetailedDiagnosisFeatureCatalog.EXHAUST.equals(profile.normalizedCode())) {
            return new DetailedDiagnosisGptFinalizeResponse(
                    label + " 징후가 우선으로 보여 배기계와 촉매 주변 과열 여부를 먼저 확인해야 합니다.",
                    "질문 답변과 현재 점수 변화를 보면 배기열, 연료 유량, 부하 반응이 배기/촉매 과열 쪽과 더 가깝습니다.",
                    List.of(
                            "즉시 확인: 배기구 주변 열감, 타는 냄새, 연기 여부를 확인하고 심하면 바로 정차하세요.",
                            "주행 중단 기준: 출력 저하가 심하거나 연기·화재 위험이 느껴지면 더 주행하지 말고 견인을 요청하세요.",
                            "직접 점검 순서: 배기구 주변 손상, 터보 호스 이탈, 흡기 누설 흔적을 눈으로 먼저 확인하세요.",
                            "정비소 요청: 촉매/배기 라인 막힘, 배기 온도, 터보 부스트 이상 여부를 우선 점검해 달라고 요청하세요.",
                            "전달할 로그: 연료 유량, 엔진 부하, 엔진 RPM, 터보 부스트, 차량 속도 변화를 함께 전달하세요."
                    ),
                    "점검 범위에 따라 약 20만~80만원 이상까지 차이가 날 수 있습니다."
            );
        }

        return new DetailedDiagnosisGptFinalizeResponse(
                label + " 징후가 우선으로 보여 냉각계 성능 저하 여부를 먼저 확인해야 합니다.",
                "질문 답변과 현재 점수 변화를 보면 냉각수 온도, 팬 동작, 전압 반응이 냉각 성능 저하 쪽과 더 가깝습니다.",
                List.of(
                        "즉시 확인: 수온 경고등, 냉각수 부족 흔적, 바닥 누수 흔적이 있는지 먼저 확인하세요.",
                        "주행 중단 기준: 수온이 계속 오르거나 팬이 돌지 않으면 더 주행하지 말고 시동을 끄고 식히세요.",
                        "직접 점검 순서: 냉각수 양, 라디에이터 캡 주변 누수, 냉각팬 작동 여부를 차례로 확인하세요.",
                        "정비소 요청: 냉각팬 모터, 서모스탯, 라디에이터 순환, 전압 저하 여부를 우선 점검해 달라고 요청하세요.",
                        "전달할 로그: 냉각수 온도, 전압, 엔진 RPM, 차량 속도, 엔진 부하 변화를 함께 전달하세요."
                ),
                "점검 범위에 따라 약 15만~70만원 이상까지 차이가 날 수 있습니다."
        );
    }

    private String topCauseCode(List<CauseCandidate> rankedCauses, String fallbackCode) {
        return rankedCauses.isEmpty() ? fallbackCode : rankedCauses.getFirst().code();
    }

    private String secondCauseCode(List<CauseCandidate> rankedCauses, String topCauseCode) {
        return rankedCauses.size() > 1 ? rankedCauses.get(1).code() : topCauseCode;
    }
}
