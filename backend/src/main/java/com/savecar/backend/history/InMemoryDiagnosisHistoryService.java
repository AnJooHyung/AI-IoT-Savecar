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

@Service
public class InMemoryDiagnosisHistoryService implements DiagnosisHistoryService {

    private final ConcurrentHashMap<String, DashboardDiagnosisMessage> records = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, VehicleStatus> lastAutoObservedStatusByVehicle = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lastAutoWatchSavedAtByScenario = new ConcurrentHashMap<>();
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
            lastAutoWatchSavedAtByScenario.put(
                    cooldownKey(vehicleId, diagnosisMessage.title()),
                    diagnosisMessage.detectedAt()
            );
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

        if (previousStatus == VehicleStatus.NORMAL && currentStatus == VehicleStatus.NORMAL) {
            return false;
        }

        if (previousStatus == VehicleStatus.WATCH && currentStatus == VehicleStatus.NORMAL) {
            return true;
        }

        if (currentStatus != VehicleStatus.WATCH) {
            return false;
        }

        Instant lastWatchSavedAt = lastAutoWatchSavedAtByScenario.get(
                cooldownKey(vehicleId, diagnosisMessage.title())
        );
        if (lastWatchSavedAt == null) {
            return true;
        }

        return !diagnosisMessage.detectedAt().isBefore(lastWatchSavedAt.plus(autoWatchCooldown));
    }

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
        if ((upper.contains("EXHAUST") && (upper.contains("OVERHEAT") || upper.contains("CATALYST"))) || title.contains("과열")) {
            return "EXHAUST_CATALYST_OVERHEAT";
        }
        if (upper.contains("COOLING") || title.contains("냉각")) {
            return "COOLING_DEGRADATION";
        }
        if (upper.contains("NORMAL") || title.contains("정상")) {
            return "NORMAL";
        }
        return upper.replaceAll("[\\s_\\-]+", "");
    }

    private String cooldownKey(String vehicleId, String title) {
        return vehicleId + "|" + canonicalTitle(title);
    }
}
