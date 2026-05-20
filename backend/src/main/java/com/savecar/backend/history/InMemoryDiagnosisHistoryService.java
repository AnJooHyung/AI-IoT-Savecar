package com.savecar.backend.history;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * dashboard 연동 안정화를 위한 메모리 기반 진단 이력 저장소다.
 * 현재 단계에서는 REST 이력/상세/review/pending-count 요구를 먼저 맞춘다.
 */
@Service
public class InMemoryDiagnosisHistoryService implements DiagnosisHistoryService {

    private final ConcurrentHashMap<String, DashboardDiagnosisMessage> records = new ConcurrentHashMap<>();

    @Override
    public DashboardDiagnosisMessage save(DashboardDiagnosisMessage diagnosisMessage) {
        records.put(diagnosisMessage.diagnosisId(), diagnosisMessage);
        return diagnosisMessage;
    }

    @Override
    public List<DashboardDiagnosisMessage> findAll() {
        return records.values().stream()
                .sorted(Comparator.comparing(DashboardDiagnosisMessage::detectedAt).reversed())
                .toList();
    }

    @Override
    public Optional<DashboardDiagnosisMessage> findByDiagnosisId(String diagnosisId) {
        return Optional.ofNullable(records.get(diagnosisId));
    }

    @Override
    public Optional<DashboardDiagnosisMessage> markReviewed(String diagnosisId) {
        DashboardDiagnosisMessage updated = records.computeIfPresent(diagnosisId, (key, current) ->
                new DashboardDiagnosisMessage(
                        current.diagnosisId(),
                        current.detectedAt(),
                        true,
                        current.status(),
                        current.triggerType(),
                        current.jobId(),
                        current.title(),
                        current.anomalyProbability(),
                        current.message(),
                        current.evidence(),
                        current.causes(),
                        current.checklist(),
                        current.solution()
                )
        );
        return Optional.ofNullable(updated);
    }

    @Override
    public long countPendingWatch() {
        return records.values().stream()
                .filter(item -> item.status() == VehicleStatus.WATCH && !item.reviewed())
                .count();
    }
}
