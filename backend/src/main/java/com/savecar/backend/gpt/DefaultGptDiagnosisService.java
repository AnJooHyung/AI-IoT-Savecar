package com.savecar.backend.gpt;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.gpt.client.StructuredDiagnosisGptClient;
import com.savecar.backend.gpt.dto.AutoDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.GptRankedCause;
import com.savecar.backend.gpt.dto.ManualDiagnosisGptRequest;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Service
public class DefaultGptDiagnosisService implements GptDiagnosisService {

    private static final Logger log = LoggerFactory.getLogger(DefaultGptDiagnosisService.class);

    private final StructuredDiagnosisGptClient structuredDiagnosisGptClient;

    public DefaultGptDiagnosisService(StructuredDiagnosisGptClient structuredDiagnosisGptClient) {
        this.structuredDiagnosisGptClient = structuredDiagnosisGptClient;
    }

    @Override
    public StructuredDiagnosisGptResponse createAutoDiagnosis(AiDiagnosisRequest request, DiagnosisEvaluation evaluation) {
        try {
            return structuredDiagnosisGptClient.createAutoDiagnosis(new AutoDiagnosisGptRequest(
                    request.vehicleId(),
                    List.of("배기/촉매 과열", "냉각 성능 저하"),
                    evaluation.problemFeatures(),
                    evaluation.featureErrors(),
                    evaluation.featureThresholds(),
                    evaluation.diagnosisResult().evidence()
            ));
        } catch (RuntimeException exception) {
            log.warn("Auto diagnosis GPT call failed. Falling back to default ranked causes.", exception);
            return fallbackAutoDiagnosis(evaluation);
        }
    }

    @Override
    public StructuredDiagnosisGptResponse createManualDiagnosis(String vehicleId, String userSymptom) {
        Instant startedAt = Instant.now();
        try {
            return structuredDiagnosisGptClient.createManualDiagnosis(new ManualDiagnosisGptRequest(vehicleId, userSymptom));
        } catch (RuntimeException exception) {
            throw classifyManualDiagnosisFailure(vehicleId, exception, Duration.between(startedAt, Instant.now()).toMillis());
        }
    }

    private ManualDiagnosisGptException classifyManualDiagnosisFailure(
            String vehicleId,
            RuntimeException exception,
            long elapsedMillis
    ) {
        Throwable rootCause = rootCauseOf(exception);
        if (rootCause instanceof TimeoutException || isBlockingTimeout(exception)) {
            log.warn(
                    "Manual diagnosis GPT call timed out. vehicleId={} requestType=manual exceptionType={} elapsedMs={}",
                    vehicleId,
                    rootCause.getClass().getSimpleName(),
                    elapsedMillis,
                    exception
            );
            return new ManualDiagnosisGptException(
                    "MANUAL_GPT_TIMEOUT",
                    "수동진단 응답 생성이 지연되고 있습니다. 잠시 후 다시 시도해 주세요.",
                    true,
                    HttpStatus.GATEWAY_TIMEOUT,
                    exception
            );
        }

        if (rootCause instanceof WebClientResponseException responseException) {
            boolean retryable = responseException.getStatusCode().is5xxServerError()
                    || responseException.getStatusCode().value() == 429;
            log.warn(
                    "Manual diagnosis GPT call failed. vehicleId={} requestType=manual exceptionType={} status={} elapsedMs={}",
                    vehicleId,
                    rootCause.getClass().getSimpleName(),
                    responseException.getStatusCode().value(),
                    elapsedMillis,
                    exception
            );
            return new ManualDiagnosisGptException(
                    "MANUAL_GPT_UPSTREAM_ERROR",
                    retryable
                            ? "수동진단 응답 생성에 실패했습니다. 잠시 후 다시 시도해 주세요."
                            : "수동진단 결과를 생성하지 못했습니다. 입력 내용을 조금 더 구체적으로 작성한 뒤 다시 시도해 주세요.",
                    retryable,
                    retryable ? HttpStatus.BAD_GATEWAY : HttpStatus.BAD_REQUEST,
                    exception
            );
        }

        log.warn(
                "Manual diagnosis GPT call failed. vehicleId={} requestType=manual exceptionType={} elapsedMs={}",
                vehicleId,
                rootCause.getClass().getSimpleName(),
                elapsedMillis,
                exception
        );
        return new ManualDiagnosisGptException(
                "MANUAL_GPT_RESPONSE_INVALID",
                "수동진단 결과를 생성하지 못했습니다. 잠시 후 다시 시도해 주세요.",
                true,
                HttpStatus.BAD_GATEWAY,
                exception
        );
    }

    private boolean isBlockingTimeout(RuntimeException exception) {
        return exception instanceof IllegalStateException
                && exception.getMessage() != null
                && exception.getMessage().contains("Timeout on blocking read");
    }

    private Throwable rootCauseOf(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private StructuredDiagnosisGptResponse fallbackAutoDiagnosis(DiagnosisEvaluation evaluation) {
        boolean coolingFirst = evaluation.problemFeatures().stream()
                .anyMatch(feature -> feature != null && feature.toLowerCase().contains("voltage"));

        GptRankedCause first = coolingFirst
                ? new GptRankedCause(
                        1,
                        "냉각 성능 저하",
                        84,
                        78,
                        null,
                        "AI 모델 결과에서 냉각수 온도 또는 전압 관련 이상 패턴이 반복적으로 감지되었습니다.",
                        List.of("냉각수 온도 상승", "전압 이상 징후"),
                        List.of(
                                "냉각수 잔량과 누수 여부를 먼저 확인해 주세요.",
                                "냉각팬 동작 여부와 라디에이터 주변 손상 여부를 점검해 주세요.",
                                "고온 경고등의 반복 점등 여부를 다시 확인해 주세요.",
                                "정비소에서 냉각계 압력 테스트와 서모스탯 점검을 요청해 주세요."
                        )
                )
                : new GptRankedCause(
                        1,
                        "배기/촉매 과열",
                        84,
                        78,
                        null,
                        "AI 모델 결과에서 배기계 과열과 연료 유량 상승 패턴이 반복적으로 감지되었습니다.",
                        List.of("배기 온도 상승", "연료 유량 증가"),
                        List.of(
                                "배기구 주변 열감과 타는 냄새, 연기 여부를 먼저 확인해 주세요.",
                                "가속 시 출력 저하와 엔진 회전수 반응을 함께 확인해 주세요.",
                                "정비소에서 배기계 막힘과 촉매/DPF 과열 여부를 우선 점검받으세요.",
                                "연료 계통과 터보 계통의 누설 또는 손상 여부도 함께 확인해 주세요."
                        )
                );

        GptRankedCause second = coolingFirst
                ? new GptRankedCause(
                        2,
                        "배기/촉매 과열",
                        68,
                        61,
                        null,
                        "배기계 쪽에서도 보조적인 이상 징후가 보여 추가 확인이 필요합니다.",
                        List.of("배기 온도 상승"),
                        List.of(
                                "차량 하부 열감과 배기 냄새를 함께 확인해 주세요.",
                                "배기계 누설이나 막힘이 없는지 정비 점검을 요청해 주세요."
                        )
                )
                : new GptRankedCause(
                        2,
                        "냉각 성능 저하",
                        68,
                        61,
                        null,
                        "냉각계 쪽 보조 징후도 일부 있어 함께 점검하는 것이 좋습니다.",
                        List.of("냉각수 온도 상승"),
                        List.of(
                                "냉각수 경고등 여부와 팬 동작 상태를 확인해 주세요.",
                                "냉각수 누수 또는 호스 손상 여부를 확인해 주세요."
                        )
                );

        return new StructuredDiagnosisGptResponse(
                "AUTO_DIAGNOSIS",
                "WATCH",
                null,
                "AI 모델 결과를 바탕으로 우선 점검해야 할 원인을 정리했습니다.",
                List.of(first, second),
                List.of(
                        "즉시 무리한 가속과 고부하 주행을 피하세요.",
                        "경고등과 타는 냄새, 출력 저하 여부를 함께 기록해 주세요.",
                        "주행을 계속해야 한다면 속도를 낮추고 차량 반응을 자주 확인해 주세요.",
                        "이상 징후가 반복되면 가까운 정비소에서 진단을 받으세요.",
                        "연기나 심한 냄새, 급격한 출력 저하가 있으면 운행을 중단하고 견인을 요청해 주세요."
                ),
                true,
                "이 결과는 AI 모델 결과와 구조화된 해석을 기반으로 한 보조 진단입니다."
        );
    }
}
