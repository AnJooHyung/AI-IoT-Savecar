package com.savecar.backend.history;

import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.util.List;
import java.util.Optional;

/**
 * 예전 skeleton 구조를 위한 no-op 저장소다.
 *
 * <p>실제 bean으로 등록되지는 않지만, 진단 이력 저장 계층의 기본 형태를 보여주기 위해 남겨둔다.</p>
 */
public class NoOpDiagnosisHistoryService implements DiagnosisHistoryService {

    @Override
    public DashboardDiagnosisMessage save(String vehicleId, DashboardDiagnosisMessage diagnosisMessage) {
        return diagnosisMessage;
    }

    @Override
    public List<DashboardDiagnosisMessage> findAll() {
        return List.of();
    }

    @Override
    public Optional<DashboardDiagnosisMessage> findByDiagnosisId(String diagnosisId) {
        return Optional.empty();
    }

    @Override
    public Optional<DashboardDiagnosisMessage> markReviewed(String diagnosisId) {
        return Optional.empty();
    }

    @Override
    public long countPendingWatch() {
        return 0;
    }
}
