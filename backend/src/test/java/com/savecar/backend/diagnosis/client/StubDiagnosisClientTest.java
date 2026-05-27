package com.savecar.backend.diagnosis.client;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiAirIntakeEcu;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiDrivingState;
import com.savecar.backend.diagnosis.dto.AiEngineEcu;
import com.savecar.backend.diagnosis.dto.AiExhaustEcu;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StubDiagnosisClientTest {

    private final StubDiagnosisClient stubDiagnosisClient = new StubDiagnosisClient();

    @Test
    void returnsNormalForInactiveNormalScenario() {
        DiagnosisResult result = stubDiagnosisClient.requestDiagnosis(sampleRequest("NORMAL", false));

        assertEquals(VehicleStatus.NORMAL, result.status());
        assertEquals(0, result.causeCandidates().size());
    }

    @Test
    void returnsWatchForActiveScenario() {
        DiagnosisResult result = stubDiagnosisClient.requestDiagnosis(sampleRequest("EXHAUST_CATALYST_OVERHEAT", true));

        assertEquals(VehicleStatus.WATCH, result.status());
        assertEquals(1, result.causeCandidates().size());
        assertEquals(4, result.evidence().size());
    }

    private AiDiagnosisRequest sampleRequest(String scenarioId, boolean scenarioActive) {
        return new AiDiagnosisRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-15T05:00:00Z"),
                "VIRTUAL_HPC",
                scenarioId,
                scenarioActive,
                10,
                1,
                List.of(
                        new AiDiagnosisSample(
                                0,
                                new AiDrivingState(18420.7, 47, 2176, "D"),
                                new AiEngineEcu(29.8, 87.0, 5.6),
                                new AiAirIntakeEcu(8.0, 45.0, 6.8),
                                new AiExhaustEcu(12.0, 15.4, 2.15, 2.4, 256.4),
                                Map.of()
                        )
                )
        );
    }
}
