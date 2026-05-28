package com.savecar.backend.gpt.client;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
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
    void buildsExhaustFocusedChecklistFromDiagnosisCause() {
        WatchGuidance guidance = client.requestWatchGuidance(request("exhaust-catalyst-overheat", "EXHAUST_CATALYST_OVERHEAT"));

        assertEquals(4, guidance.checklist().size());
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("배출가스") || item.contains("배기")));
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("열기") || item.contains("냄새")));
    }

    @Test
    void buildsCoolingFocusedChecklistForCoolingDegradation() {
        WatchGuidance guidance = client.requestWatchGuidance(request("cooling-degradation", "COOLING_DEGRADATION"));

        assertEquals(4, guidance.checklist().size());
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("냉각")));
        assertTrue(guidance.checklist().stream().anyMatch(item -> item.contains("냉각수")));
    }

    @Test
    void doesNotAskForUnsafeChecks() {
        WatchGuidance guidance = client.requestWatchGuidance(request("exhaust-catalyst-overheat", "EXHAUST_CATALYST_OVERHEAT"));

        assertTrue(guidance.checklist().stream().noneMatch(item -> item.contains("만져")));
        assertTrue(guidance.checklist().stream().noneMatch(item -> item.contains("분해")));
        assertTrue(guidance.checklist().stream().noneMatch(item -> item.contains("공구")));
    }

    private GptGuidanceRequest request(String causeCode, String scenarioId) {
        return new GptGuidanceRequest(
                new AiDiagnosisRequest(
                        "DIESEL-001",
                        OffsetDateTime.parse("2026-05-22T09:00:00Z"),
                        "SIMULATOR_ECU_WINDOW",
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
                        List.of(new CauseCandidate(causeCode, causeCode, 0.78)),
                        0.78,
                        List.of()
                )
        );
    }
}
