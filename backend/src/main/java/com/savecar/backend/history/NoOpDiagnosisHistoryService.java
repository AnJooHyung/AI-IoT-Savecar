package com.savecar.backend.history;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import org.springframework.stereotype.Service;

@Service
/**
 * DB 비활성 상태에서도 흐름이 깨지지 않도록 두는 no-op 진단 이력 구현이다.
 */
public class NoOpDiagnosisHistoryService implements DiagnosisHistoryService {

    @Override
    public void save(DiagnosisResult diagnosisResult) {
        // Persistence skeleton only. Actual Track B history storage is implemented later.
    }
}
