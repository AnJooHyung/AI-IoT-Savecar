package com.savecar.backend.gpt;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.client.GptClient;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DefaultGptEnrichmentServiceTest {

    @Mock
    private GptClient gptClient;

    @Test
    void returnsEmptyWhenGptModeIsDisabled() {
        DefaultGptEnrichmentService service = new DefaultGptEnrichmentService(gptClient, "disabled");

        Optional<WatchGuidance> result = service.enrichIfWatch(watchDiagnosis(), aiRequest());

        assertTrue(result.isEmpty());
        verify(gptClient, never()).requestWatchGuidance(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void returnsEmptyWhenStatusIsNormal() {
        DefaultGptEnrichmentService service = new DefaultGptEnrichmentService(gptClient, "stub");

        Optional<WatchGuidance> result = service.enrichIfWatch(normalDiagnosis(), aiRequest());

        assertEquals(Optional.empty(), result);
        verify(gptClient, never()).requestWatchGuidance(org.mockito.ArgumentMatchers.any());
    }

    private AiDiagnosisRequest aiRequest() {
        return new AiDiagnosisRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-15T05:00:00Z"),
                "VIRTUAL_HPC",
                "SMELL_EXHAUST",
                true,
                10,
                1,
                List.of()
        );
    }

    private DiagnosisResult watchDiagnosis() {
        return new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-15T05:00:00Z"),
                VehicleStatus.WATCH,
                0.74,
                0.24,
                List.of(),
                0.78,
                List.of()
        );
    }

    private DiagnosisResult normalDiagnosis() {
        return new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-15T05:00:00Z"),
                VehicleStatus.NORMAL,
                0.04,
                0.0,
                List.of(),
                0.97,
                List.of()
        );
    }
}
