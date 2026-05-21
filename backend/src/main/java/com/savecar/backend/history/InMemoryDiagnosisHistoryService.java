package com.savecar.backend.history;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * dashboard 연동을 위한 메모리 기반 진단 이력 저장소다.
 *
 * <p>자동 진단은 10초마다 계속 발생하므로, 이 저장소는 아래 정책으로 이력을 줄인다.</p>
 *
 * <ul>
 *     <li>수동 진단은 항상 저장한다.</li>
 *     <li>자동 NORMAL은 처음부터 계속 쌓지 않는다.</li>
 *     <li>자동 WATCH는 상태가 바뀔 때 저장한다.</li>
 *     <li>같은 WATCH가 계속 이어지면 쿨다운이 지난 뒤에만 다시 저장한다.</li>
 *     <li>WATCH에서 NORMAL로 복귀하는 자동 진단은 복귀 이벤트로 저장한다.</li>
 * </ul>
 */
@Service
public class InMemoryDiagnosisHistoryService implements DiagnosisHistoryService {

    private final ConcurrentHashMap<String, DashboardDiagnosisMessage> records = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, VehicleStatus> lastAutoObservedStatusByVehicle = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lastAutoWatchSavedAtByVehicle = new ConcurrentHashMap<>();
    private final Duration autoWatchCooldown;

    public InMemoryDiagnosisHistoryService(
            @Value("${savecar.diagnosis.auto-watch-cooldown-seconds:300}") long autoWatchCooldownSeconds
    ) {
        this.autoWatchCooldown = Duration.ofSeconds(autoWatchCooldownSeconds);
    }

    @Override
    public DashboardDiagnosisMessage save(String vehicleId, DashboardDiagnosisMessage diagnosisMessage) {
        if (diagnosisMessage.triggerType() == DiagnosisTriggerType.MANUAL) {
            records.put(diagnosisMessage.diagnosisId(), diagnosisMessage);
            return diagnosisMessage;
        }

        VehicleStatus currentStatus = diagnosisMessage.status();
        VehicleStatus previousStatus = lastAutoObservedStatusByVehicle.put(vehicleId, currentStatus);

        if (!shouldPersistAutomaticDiagnosis(vehicleId, diagnosisMessage, previousStatus)) {
            return diagnosisMessage;
        }

        records.put(diagnosisMessage.diagnosisId(), diagnosisMessage);
        if (currentStatus == VehicleStatus.WATCH) {
            lastAutoWatchSavedAtByVehicle.put(vehicleId, diagnosisMessage.detectedAt());
        }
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

    /**
     * 자동 진단 이력을 이벤트 중심으로 저장할지 판단한다.
     */
    private boolean shouldPersistAutomaticDiagnosis(
            String vehicleId,
            DashboardDiagnosisMessage diagnosisMessage,
            VehicleStatus previousStatus
    ) {
        VehicleStatus currentStatus = diagnosisMessage.status();

        if (previousStatus == null) {
            return currentStatus == VehicleStatus.WATCH;
        }

        if (previousStatus != currentStatus) {
            return true;
        }

        if (currentStatus == VehicleStatus.NORMAL) {
            return false;
        }

        Instant lastWatchSavedAt = lastAutoWatchSavedAtByVehicle.get(vehicleId);
        if (lastWatchSavedAt == null) {
            return true;
        }

        return !diagnosisMessage.detectedAt().isBefore(lastWatchSavedAt.plus(autoWatchCooldown));
    }
}
