package com.savecar.backend.gpt;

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
            return detailedDiagnosisGptClient.startSession(request);
        } catch (RuntimeException exception) {
            log.warn("Detailed diagnosis GPT start failed. Falling back to default question set.", exception);
            return fallbackStartSession(request);
        }
    }

    @Override
    public DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        try {
            return detailedDiagnosisGptClient.finalizeSession(request);
        } catch (RuntimeException exception) {
            log.warn("Detailed diagnosis GPT finalize failed. Falling back to default summary.", exception);
            return fallbackFinalizeSession(request);
        }
    }

    private DetailedDiagnosisGptStartResponse fallbackStartSession(DetailedDiagnosisGptStartRequest request) {
        String topCause = request.rankedCauses().isEmpty() ? "냉각 성능 저하" : request.rankedCauses().getFirst().label();
        String topCauseCode = request.rankedCauses().isEmpty() ? "cooling-degradation" : request.rankedCauses().getFirst().code();
        String secondCauseCode = request.rankedCauses().size() > 1 ? request.rankedCauses().get(1).code() : topCauseCode;
        boolean exhaustLike = topCause.contains("배기") || topCause.contains("촉매");

        return new DetailedDiagnosisGptStartResponse(List.of(
                new DetailedDiagnosisGptQuestion(
                        "q1",
                        "계기판에 냉각수 온도 경고가 켜지거나 수온이 평소보다 높아진 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, 8, secondCauseCode, 2),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", 12.0, "VOLTAGE", 6.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, -6, secondCauseCode, 2),
                                        Map.of("ENGINE_COOLANT_TEMPERATURE", -8.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q2",
                        "주행 중 출력 저하나 가속 반응 지연, RPM 급상승이 평소보다 뚜렷했나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, 7, secondCauseCode, 3),
                                        Map.of("ENGINE_LOAD", 9.0, "ENGINE_RPM", 6.0, "FUEL_FLOW_RATE_HOUR", 5.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, -4),
                                        Map.of("ENGINE_LOAD", -6.0, "ENGINE_RPM", -4.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                ),
                new DetailedDiagnosisGptQuestion(
                        "q3",
                        "엔진룸이나 차량 하부에서 열감이 강하거나 타는 냄새가 난 적이 있나요?",
                        List.of("YES", "NO", "UNKNOWN"),
                        Map.of(
                                "YES", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, exhaustLike ? 9 : 4, secondCauseCode, exhaustLike ? 1 : 4),
                                        Map.of("TURBO_BOOST", 8.0, "FUEL_FLOW_RATE_HOUR", 6.0)
                                ),
                                "NO", new DetailedDiagnosisGptAnswerEffect(
                                        Map.of(topCauseCode, -5),
                                        Map.of("TURBO_BOOST", -6.0)
                                ),
                                "UNKNOWN", new DetailedDiagnosisGptAnswerEffect(Map.of(), Map.of())
                        )
                )
        ));
    }

    private DetailedDiagnosisGptFinalizeResponse fallbackFinalizeSession(DetailedDiagnosisGptFinalizeRequest request) {
        CauseCandidate topCause = request.rankedCauses().isEmpty() ? null : request.rankedCauses().getFirst();
        String label = topCause == null ? "추가 점검 필요" : topCause.label();
        return new DetailedDiagnosisGptFinalizeResponse(
                label + "를 우선 확인하는 것이 좋습니다.",
                "질문 응답과 현재 점수 변화를 기준으로 우선 점검 대상과 조치 방향을 정리했습니다.",
                List.of(
                        "즉시 확인: 계기판 경고등, 타는 냄새, 연기, 과열 징후를 먼저 확인하세요.",
                        "주행 확인: 출력 저하와 RPM 반응이 언제 발생하는지 기록해 두세요.",
                        "냉각계 점검: 냉각수 수준, 팬 동작, 누수 흔적을 점검하세요.",
                        "흡기·배기 점검: 터보 호스, 배기계 연결부, 막힘 또는 누설 여부를 확인하세요.",
                        "정비소 점검: 증상이 반복되면 센서 로그와 함께 전문 정비소 점검을 받으세요."
                ),
                "점검 범위와 부품 상태에 따라 비용이 달라질 수 있습니다."
        );
    }
}
