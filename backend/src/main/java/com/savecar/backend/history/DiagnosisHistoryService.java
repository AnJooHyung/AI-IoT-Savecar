package com.savecar.backend.history;

import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.util.List;
import java.util.Optional;

/**
 * 진단 이력 저장소 동작을 추상화한 서비스 인터페이스다.
 */
public interface DiagnosisHistoryService {

    DashboardDiagnosisMessage save(DashboardDiagnosisMessage diagnosisMessage);

    List<DashboardDiagnosisMessage> findAll();

    Optional<DashboardDiagnosisMessage> findByDiagnosisId(String diagnosisId);

    Optional<DashboardDiagnosisMessage> markReviewed(String diagnosisId);

    long countPendingWatch();
}
