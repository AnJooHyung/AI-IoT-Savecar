package com.savecar.backend.history;

import com.savecar.backend.diagnosis.dto.DiagnosisResult;

/**
 * 진단 이력 저장 동작을 추상화한 서비스 인터페이스다.
 */
public interface DiagnosisHistoryService {

    void save(DiagnosisResult diagnosisResult);
}
