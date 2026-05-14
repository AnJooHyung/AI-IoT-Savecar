package com.savecar.backend.history;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import org.springframework.stereotype.Service;

@Service
public class NoOpDiagnosisHistoryService implements DiagnosisHistoryService {

    @Override
    public void save(DiagnosisResult diagnosisResult) {
        // Persistence skeleton only. Actual Track B history storage is implemented later.
    }
}
