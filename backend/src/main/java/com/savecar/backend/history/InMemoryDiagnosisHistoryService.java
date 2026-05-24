package com.savecar.backend.history;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * dashboard 연동용 메모리 기반 진단 이력 저장소다.
 *
 * <p>자동 진단은 10초마다 계속 들어오므로 "모든 샘플 저장" 대신
 * "의미 있는 변화만 저장" 정책을 적용한다.</p>
 *
 * <ul>
 *     <li>수동 진단은 기본적으로 저장한다.</li>
 *     <li>자동 NORMAL -> NORMAL 반복은 저장하지 않는다.</li>
 *     <li>자동 WATCH -> WATCH 반복은 쿨다운 이후에만 다시 저장한다.</li>
 *     <li>WATCH -> NORMAL 복귀는 복귀 이벤트로 저장한다.</li>
 *     <li>직전 자동/수동 진단과 사실상 같은 결과면 이력 중복을 막는다.</li>
 * </ul>
 */
@Service
public class InMemoryDiagnosisHistoryService implements DiagnosisHistoryService {

    private final ConcurrentHashMap<String, DashboardDiagnosisMessage> records = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, VehicleStatus> lastAutoObservedStatusByVehicle = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lastAutoWatchSavedAtByVehicle = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, DashboardDiagnosisMessage> lastSavedDiagnosisByVehicle = new ConcurrentHashMap<>();
    private final Duration autoWatchCooldown;
    private final Duration duplicateWindow = Duration.ofSeconds(30);

    public InMemoryDiagnosisHistoryService(
            @Value("${savecar.diagnosis.auto-watch-cooldown-seconds:300}") long autoWatchCooldownSeconds
    ) {
        this.autoWatchCooldown = Duration.ofSeconds(autoWatchCooldownSeconds);
    }

    @Override
    public DashboardDiagnosisMessage save(String vehicleId, DashboardDiagnosisMessage diagnosisMessage) {
        if (!shouldPersistDiagnosis(vehicleId, diagnosisMessage)) {
            return diagnosisMessage;
        }

        records.put(diagnosisMessage.diagnosisId(), diagnosisMessage);
        lastSavedDiagnosisByVehicle.put(vehicleId, diagnosisMessage);
        if (diagnosisMessage.triggerType() == DiagnosisTriggerType.AUTO
                && diagnosisMessage.status() == VehicleStatus.WATCH) {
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
     * 자동 진단은 상태 변화와 WATCH 쿨다운 정책으로 저장하고,
     * 수동 진단은 직전 결과와 사실상 같지 않을 때만 저장한다.
     */
    private boolean shouldPersistDiagnosis(String vehicleId, DashboardDiagnosisMessage diagnosisMessage) {
        DashboardDiagnosisMessage lastSavedDiagnosis = lastSavedDiagnosisByVehicle.get(vehicleId);
        if (isRecentSemanticDuplicate(lastSavedDiagnosis, diagnosisMessage)) {
            return false;
        }

        if (diagnosisMessage.triggerType() == DiagnosisTriggerType.MANUAL) {
            return true;
        }

        VehicleStatus currentStatus = diagnosisMessage.status();
        VehicleStatus previousStatus = lastAutoObservedStatusByVehicle.put(vehicleId, currentStatus);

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

    /**
     * 자동 결과 직후 동일한 수동 결과가 이어질 수 있으므로,
     * 상태/원인/확률이 사실상 같은 경우는 한 건의 진단 이벤트로 취급한다.
     */
    private boolean isRecentSemanticDuplicate(
            DashboardDiagnosisMessage previous,
            DashboardDiagnosisMessage current
    ) {
        if (previous == null) {
            return false;
        }
        if (Duration.between(previous.detectedAt(), current.detectedAt()).abs().compareTo(duplicateWindow) > 0) {
            return false;
        }
        if (previous.status() != current.status()) {
            return false;
        }
        if (!canonicalTitle(previous.title()).equals(canonicalTitle(current.title()))) {
            return false;
        }

        int previousProbability = previous.anomalyProbability() == null ? 0 : previous.anomalyProbability();
        int currentProbability = current.anomalyProbability() == null ? 0 : current.anomalyProbability();
        return Math.abs(previousProbability - currentProbability) <= 1;
    }

    private String canonicalTitle(String title) {
        if (title == null || title.isBlank()) {
            return "";
        }

        String upper = title.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("DPF") && (upper.contains("BLOCKAGE") || title.contains("막힘"))) {
            return "DPF_BLOCKAGE";
        }
        if ((upper.contains("EXHAUST") && upper.contains("OVERHEAT")) || title.contains("과열")) {
            return "EXHAUST_OVERHEAT";
        }
        if (upper.contains("COOLING") || title.contains("냉각")) {
            return "COOLING_DEGRADATION";
        }
        if ((upper.contains("SMELL") && upper.contains("EXHAUST")) || title.contains("매연") || title.contains("배기가스")) {
            return "SMELL_EXHAUST";
        }
        if ((upper.contains("SMELL") && upper.contains("BURN")) || title.contains("타는 냄새")) {
            return "SMELL_BURNING";
        }
        if ((upper.contains("SMELL") && upper.contains("FUEL")) || title.contains("연료 냄새")) {
            return "SMELL_FUEL";
        }
        if (upper.contains("NORMAL") || title.contains("정상")) {
            return "NORMAL";
        }
        return upper.replaceAll("[\\s_\\-]+", "");
    }
}
