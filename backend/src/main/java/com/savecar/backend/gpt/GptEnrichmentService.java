package com.savecar.backend.gpt;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.Optional;

public interface GptEnrichmentService {

    Optional<WatchGuidance> enrichIfWatch(DiagnosisResult diagnosisResult, AiDiagnosisRequest aiDiagnosisRequest);
}
