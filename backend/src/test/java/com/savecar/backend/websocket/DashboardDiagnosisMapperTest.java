package com.savecar.backend.websocket;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardDiagnosisMapperTest {

    private final DashboardDiagnosisMapper mapper = new DashboardDiagnosisMapper();

    @Test
    void mapsNormalDiagnosisPayload() {
        DiagnosisResult diagnosisResult = new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-15T00:00:00Z"),
                VehicleStatus.NORMAL,
                0.03,
                0.0,
                List.of(),
                0.98,
                List.of()
        );

        DashboardDiagnosisMessage message = mapper.toDashboardDiagnosisMessage(
                diagnosisResult,
                Optional.empty(),
                new DiagnosisMessageContext(
                        "diag-001",
                        Instant.parse("2026-05-15T00:00:00Z"),
                        true,
                        DiagnosisTriggerType.AUTO,
                        null
                )
        );

        assertEquals("diag-001", message.diagnosisId());
        assertEquals(DiagnosisTriggerType.AUTO, message.triggerType());
        assertTrue(message.reviewed());
        assertEquals(VehicleStatus.NORMAL, message.status());
        assertEquals(3, message.anomalyProbability());
        assertTrue(message.checklist().isEmpty());
        assertEquals(message.title(), message.solution().primaryCause());
    }

    @Test
    void mapsWatchDiagnosisPayload() {
        DiagnosisResult diagnosisResult = new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-15T00:00:00Z"),
                VehicleStatus.WATCH,
                0.67,
                0.22,
                List.of(new CauseCandidate(
                        "temp-sensor",
                        "Temperature sensor anomaly",
                        72.0,
                        1,
                        72,
                        65,
                        70,
                        "Temperature-related signals dominate.",
                        List.of("Coolant temperature increased"),
                        List.of("Inspect coolant temperature sensor")
                )),
                0.68,
                List.of(new EvidenceItem("coolantTemp", 104.5, 92.0, 12.5))
        );
        WatchGuidance guidance = new WatchGuidance(
                List.of("Has the coolant warning lamp appeared?", "Is there a burning smell from the engine bay?"),
                "Heat-related abnormal signs were detected. Reduce driving load and inspect the vehicle.",
                List.of("Pull over safely", "Check coolant condition"),
                "KRW 50,000 to 120,000",
                "Cooling-related abnormal signs remain likely."
        );

        DashboardDiagnosisMessage message = mapper.toDashboardDiagnosisMessage(
                diagnosisResult,
                Optional.of(guidance),
                new DiagnosisMessageContext(
                        "diag-002",
                        Instant.parse("2026-05-15T00:00:00Z"),
                        false,
                        DiagnosisTriggerType.MANUAL,
                        "job-123"
                )
        );

        assertEquals("diag-002", message.diagnosisId());
        assertEquals(DiagnosisTriggerType.MANUAL, message.triggerType());
        assertEquals("job-123", message.jobId());
        assertEquals(VehicleStatus.WATCH, message.status());
        assertEquals("Temperature sensor anomaly", message.title());
        assertEquals(72, message.anomalyProbability());
        assertEquals(1, message.causes().size());
        assertEquals("Temperature sensor anomaly", message.causes().get(0).name());
        assertEquals(1, message.evidence().size());
        assertEquals(2, message.checklist().size());
        assertEquals("Temperature sensor anomaly", message.solution().primaryCause());
        assertEquals("KRW 50,000 to 120,000", message.solution().estimatedCost());
    }
}
