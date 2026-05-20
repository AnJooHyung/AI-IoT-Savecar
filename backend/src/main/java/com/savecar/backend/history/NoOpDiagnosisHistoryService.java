package com.savecar.backend.history;

import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.util.List;
import java.util.Optional;

/**
 * 이전 skeleton 구현을 기록용으로 남겨 둔 no-op 저장소다.
 * 실제 bean으로 등록하지는 않으며, 메모리 저장소 도입 전 구조 참고용 역할만 한다.
 */
public class NoOpDiagnosisHistoryService implements DiagnosisHistoryService {

    @Override
    public DashboardDiagnosisMessage save(DashboardDiagnosisMessage diagnosisMessage) {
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
