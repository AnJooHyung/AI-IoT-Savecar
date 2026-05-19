package com.savecar.backend.gpt;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.Optional;

/**
 * WATCH 상태에서 후속 가이드를 생성하는 서비스 계약이다.
 */
public interface GptEnrichmentService {

    Optional<WatchGuidance> enrichIfWatch(DiagnosisResult diagnosisResult, AiDiagnosisRequest aiDiagnosisRequest);
}
