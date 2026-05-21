package com.savecar.backend.history;

import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.util.List;
import java.util.Optional;

/**
 * 진단 이력 저장소 동작을 추상화한 서비스 인터페이스다.
 */
public interface DiagnosisHistoryService {

    /**
     * vehicle 단위 저장 정책을 적용해 진단 이력을 저장한다.
     *
     * <p>현재는 자동 진단과 수동 진단의 저장 정책이 다르므로
     * vehicleId를 함께 받아 같은 차량의 자동 진단 흐름을 추적한다.</p>
     */
    DashboardDiagnosisMessage save(String vehicleId, DashboardDiagnosisMessage diagnosisMessage);

    List<DashboardDiagnosisMessage> findAll();

    Optional<DashboardDiagnosisMessage> findByDiagnosisId(String diagnosisId);

    Optional<DashboardDiagnosisMessage> markReviewed(String diagnosisId);

    long countPendingWatch();
}
