package com.savecar.backend.diagnosis.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PythonProcessDiagnosisClientTest {

    @Test
    void fallsBackToWatchForActiveDemoScenarioWhenLocalModelCannotRun() {
        PythonProcessDiagnosisClient client = unavailableModelClient();

        DiagnosisResult result = client.requestDiagnosis(sampleRequest("EXHAUST_CATALYST_OVERHEAT", true));

        assertEquals(VehicleStatus.WATCH, result.status());
        assertEquals("exhaust-catalyst-overheat", result.causeCandidates().get(0).code());
    }

    @Test
    void fallsBackToNormalForInactiveScenarioWhenLocalModelCannotRun() {
        PythonProcessDiagnosisClient client = unavailableModelClient();

        DiagnosisResult result = client.requestDiagnosis(sampleRequest("NORMAL", false));

        assertEquals(VehicleStatus.NORMAL, result.status());
    }

    private PythonProcessDiagnosisClient unavailableModelClient() {
        return new PythonProcessDiagnosisClient(
                new ObjectMapper(),
                "python-command-that-does-not-exist",
                "python/ai_runner.py",
                "missing-ai-package",
                "missing-model.pth",
                1,
                1,
                0.075
        );
    }

    private AiDiagnosisRequest sampleRequest(String scenarioId, boolean scenarioActive) {
        return new AiDiagnosisRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-20T12:00:00Z"),
                "SIMULATOR_ECU_WINDOW",
                scenarioId,
                scenarioActive,
                10,
                1,
                List.of(new AiDiagnosisSample(
                        0,
                        null,
                        Map.of(
                                "EngineCoolantTemperature(\u00B0C)", 2400.0,
                                "EngineLoad(%)", 1300.0,
                                "EngineRPM(RPM)", 7200.0,
                                "Speed(OBD)(KM/h)", 20.0,
                                "IntakeAirTemperature(\u00B0C)", 2100.0,
                                "TimingAdvance(\u00B0)", 1900.0,
                                "TurboBoost&VacuumGauge(psi)", 1400.0,
                                "FuelFlowRate/Hour(l/hr)", 1200.0,
                                "Voltage(OBDAdapter)(V)", 0.2
                        )
                ))
        );
    }
}
