package com.savecar.backend.diagnosis.client;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiDrivingState;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StubDiagnosisClientTest {

    private static final String COOLANT_KEY = "EngineCoolantTemperature(\u00B0C)";
    private static final String LOAD_KEY = "EngineLoad(%)";
    private static final String FUEL_KEY = "FuelFlowRate/Hour(l/hr)";
    private static final String INTAKE_KEY = "IntakeAirTemperature(\u00B0C)";

    private final StubDiagnosisClient stubDiagnosisClient = new StubDiagnosisClient();

    @Test
    void returnsNormalForInactiveNormalScenario() {
        DiagnosisResult result = stubDiagnosisClient.requestDiagnosis(sampleRequest("NORMAL", false));

        assertEquals(VehicleStatus.NORMAL, result.status());
        assertEquals(0, result.causeCandidates().size());
    }

    @Test
    void returnsWatchForSupportedActiveScenario() {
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
                                Map.of(
                                        COOLANT_KEY, 87.0,
                                        LOAD_KEY, 29.8,
                                        FUEL_KEY, 5.6,
                                        INTAKE_KEY, 45.0
                                )
                        )
                )
        );
    }
}
