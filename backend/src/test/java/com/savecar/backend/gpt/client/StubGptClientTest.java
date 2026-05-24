package com.savecar.backend.gpt.client;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StubGptClientTest {

    private final StubGptClient client = new StubGptClient();

    @Test
    void buildsDirectInspectionChecklistForDpfBlockage() {
        WatchGuidance guidance = client.requestWatchGuidance(request("DPF_BLOCKAGE"));

        assertEquals(4, guidance.checklist().size());
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("계기판")));
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("배기구")));
        assertTrue(guidance.checklist().stream().noneMatch(item -> item.contains("주행 중 다시")));
    }

    @Test
    void buildsCoolingFocusedChecklistForCoolingDegradation() {
        WatchGuidance guidance = client.requestWatchGuidance(request("COOLING_DEGRADATION"));

        assertEquals(4, guidance.checklist().size());
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("냉각수")));
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("보조탱크")));
    }

    @Test
    void doesNotAskForUnsafeChecks() {
        WatchGuidance guidance = client.requestWatchGuidance(request("EXHAUST_CATALYST_OVERHEAT"));

        assertTrue(guidance.checklist().stream().noneMatch(item -> item.contains("만져")));
        assertTrue(guidance.checklist().stream().noneMatch(item -> item.contains("하부")));
        assertTrue(guidance.checklist().stream().noneMatch(item -> item.contains("공구")));
    }

    private GptGuidanceRequest request(String scenarioId) {
        return new GptGuidanceRequest(
                new AiDiagnosisRequest(
                        "DIESEL-001",
                        OffsetDateTime.parse("2026-05-22T09:00:00Z"),
                        "SIMULATOR_LEGACY_WINDOW",
                        scenarioId,
                        true,
                        10,
                        1,
                        List.of()
                ),
                new DiagnosisResult(
                        "DIESEL-001",
                        Instant.parse("2026-05-22T09:00:00Z"),
                        VehicleStatus.WATCH,
                        0.74,
                        0.24,
                        List.of(),
                        0.78,
                        List.of()
                )
        );
    }
}
