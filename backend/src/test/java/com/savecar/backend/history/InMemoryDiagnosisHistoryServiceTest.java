package com.savecar.backend.history;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InMemoryDiagnosisHistoryServiceTest {

    @Test
    void doesNotPersistRepeatedAutomaticNormalStates() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("auto-normal-1", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.AUTO, "정상 주행 상태", 97));
        service.save("DIESEL-001", message("auto-normal-2", Instant.parse("2026-05-21T01:00:10Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.AUTO, "정상 주행 상태", 97));

        assertEquals(0, service.findAll().size());
    }

    @Test
    void persistsAutomaticWatchStateChangesAndRecovery() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("auto-watch-1", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO, "배기/촉매 과열", 78));
        service.save("DIESEL-001", message("auto-normal-1", Instant.parse("2026-05-21T01:00:10Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.AUTO, "정상 주행 상태", 97));

        assertEquals(2, service.findAll().size());
    }

    @Test
    void appliesCooldownToRepeatedAutomaticWatchStates() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("auto-watch-1", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO, "배기/촉매 과열", 78));
        service.save("DIESEL-001", message("auto-watch-2", Instant.parse("2026-05-21T01:01:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO, "배기/촉매 과열", 78));
        service.save("DIESEL-001", message("auto-watch-3", Instant.parse("2026-05-21T01:06:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO, "배기/촉매 과열", 78));

        assertEquals(
                List.of("auto-watch-3", "auto-watch-1"),
                service.findAll().stream().map(DashboardDiagnosisMessage::diagnosisId).toList()
        );
    }

    @Test
    void skipsManualDiagnosisWhenItDuplicatesRecentAutomaticWatch() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("auto-watch-1", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO, "EXHAUST_CATALYST_OVERHEAT", 78));
        service.save("DIESEL-001", message("manual-watch-1", Instant.parse("2026-05-21T01:00:12Z"), VehicleStatus.WATCH, DiagnosisTriggerType.MANUAL, "배기/촉매 과열", 78));

        assertEquals(List.of("auto-watch-1"), service.findAll().stream().map(DashboardDiagnosisMessage::diagnosisId).toList());
    }

    @Test
    void persistsDifferentManualDiagnosisResults() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("manual-normal", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.MANUAL, "정상 주행 상태", 97));
        service.save("DIESEL-001", message("manual-watch", Instant.parse("2026-05-21T01:00:40Z"), VehicleStatus.WATCH, DiagnosisTriggerType.MANUAL, "냉각 성능 저하", 81));

        assertEquals(2, service.findAll().size());
    }

    private DashboardDiagnosisMessage message(
            String diagnosisId,
            Instant detectedAt,
            VehicleStatus status,
            DiagnosisTriggerType triggerType,
            String title,
            int anomalyProbability
    ) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                detectedAt,
                status == VehicleStatus.NORMAL,
                status,
                triggerType,
                triggerType == DiagnosisTriggerType.MANUAL ? "job-1" : null,
                title,
                anomalyProbability,
                status == VehicleStatus.WATCH ? "점검이 필요한 이상 신호입니다." : "현재 수집된 기준값에서는 정상 범위입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}
