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
        assertEquals("정상 주행 상태", message.title());
        assertEquals(98, message.anomalyProbability());
        assertTrue(message.checklist().isEmpty());
        assertEquals("정상 주행 상태", message.solution().primaryCause());
    }

    @Test
    void mapsWatchDiagnosisPayload() {
        DiagnosisResult diagnosisResult = new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-15T00:00:00Z"),
                VehicleStatus.WATCH,
                0.67,
                0.22,
                List.of(new CauseCandidate("temp-sensor", "온도 센서 이상", 0.72)),
                0.68,
                List.of(new EvidenceItem("coolantTemp", 104.5, 92.0, 12.5))
        );
        WatchGuidance guidance = new WatchGuidance(
                List.of("냉각수 경고등이 들어오나요?", "엔진룸 냄새가 심한가요?"),
                "과열 징후가 있어 무리한 주행은 피하는 것이 좋습니다.",
                List.of("안전한 곳에 정차", "냉각수 상태 점검"),
                "5만~12만원",
                "냉각 계통 이상 가능성이 있습니다."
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
        assertEquals("온도 센서 이상", message.title());
        assertEquals(68, message.anomalyProbability());
        assertEquals(1, message.causes().size());
        assertEquals("온도 센서 이상", message.causes().get(0).name());
        assertEquals(1, message.evidence().size());
        assertEquals(2, message.checklist().size());
        assertEquals("온도 센서 이상", message.solution().primaryCause());
        assertEquals("5만~12만원", message.solution().estimatedCost());
    }
}
