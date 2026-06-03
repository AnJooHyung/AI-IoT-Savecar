package com.savecar.backend.gpt;

import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptFinalizeResponse;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartRequest;
import com.savecar.backend.gpt.dto.DetailedDiagnosisGptStartResponse;

public interface DetailedDiagnosisGptService {

    DetailedDiagnosisGptStartResponse startSession(DetailedDiagnosisGptStartRequest request);

    DetailedDiagnosisGptFinalizeResponse finalizeSession(DetailedDiagnosisGptFinalizeRequest request);
}
