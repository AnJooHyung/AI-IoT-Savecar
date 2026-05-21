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

        service.save("DIESEL-001", message("auto-normal-1", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.AUTO));
        service.save("DIESEL-001", message("auto-normal-2", Instant.parse("2026-05-21T01:00:10Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.AUTO));

        assertEquals(0, service.findAll().size());
    }

    @Test
    void persistsAutomaticWatchStateChangesAndRecovery() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("auto-watch-1", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO));
        service.save("DIESEL-001", message("auto-normal-1", Instant.parse("2026-05-21T01:00:10Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.AUTO));

        assertEquals(2, service.findAll().size());
    }

    @Test
    void appliesCooldownToRepeatedAutomaticWatchStates() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("auto-watch-1", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO));
        service.save("DIESEL-001", message("auto-watch-2", Instant.parse("2026-05-21T01:01:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO));
        service.save("DIESEL-001", message("auto-watch-3", Instant.parse("2026-05-21T01:06:00Z"), VehicleStatus.WATCH, DiagnosisTriggerType.AUTO));

        assertEquals(List.of("auto-watch-3", "auto-watch-1"), service.findAll().stream().map(DashboardDiagnosisMessage::diagnosisId).toList());
    }

    @Test
    void alwaysPersistsManualDiagnoses() {
        InMemoryDiagnosisHistoryService service = new InMemoryDiagnosisHistoryService(300);

        service.save("DIESEL-001", message("manual-normal", Instant.parse("2026-05-21T01:00:00Z"), VehicleStatus.NORMAL, DiagnosisTriggerType.MANUAL));
        service.save("DIESEL-001", message("manual-watch", Instant.parse("2026-05-21T01:00:10Z"), VehicleStatus.WATCH, DiagnosisTriggerType.MANUAL));

        assertEquals(2, service.findAll().size());
    }

    private DashboardDiagnosisMessage message(
            String diagnosisId,
            Instant detectedAt,
            VehicleStatus status,
            DiagnosisTriggerType triggerType
    ) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                detectedAt,
                status == VehicleStatus.NORMAL,
                status,
                triggerType,
                triggerType == DiagnosisTriggerType.MANUAL ? "job-1" : null,
                status == VehicleStatus.WATCH ? "이상 감지" : "정상 주행 상태",
                status == VehicleStatus.WATCH ? 78 : 97,
                status == VehicleStatus.WATCH ? "주의가 필요한 결과입니다." : "정상 범위입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}
