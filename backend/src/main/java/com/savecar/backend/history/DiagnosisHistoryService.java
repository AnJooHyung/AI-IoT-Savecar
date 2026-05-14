package com.savecar.backend.history;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;

public interface DiagnosisHistoryService {

    void save(DiagnosisResult diagnosisResult);
}
