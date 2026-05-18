package com.savecar.backend.simulator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.AirIntakeEcuSnapshot;
import com.savecar.backend.simulator.dto.EngineEcuSnapshot;
import com.savecar.backend.simulator.dto.ExhaustEcuSnapshot;
import com.savecar.backend.simulator.dto.LegacyEcuSignals;
import com.savecar.backend.simulator.dto.LegacyNodeSignals;
import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorEcuGroups;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SensorDataController.class)
class SensorDataControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DiagnosisOrchestrationService diagnosisOrchestrationService;

    @Test
    void acceptsValidSnapshotPayload() throws Exception {
        SimulatorSnapshotRequest request = sampleRequest(true, "SMELL_EXHAUST");

        mockMvc.perform(post("/sensor/data")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        verify(diagnosisOrchestrationService, times(1)).handleSimulatorSnapshot(any(SimulatorSnapshotRequest.class));
    }

    @Test
    void acceptsLegacyTrackBPayload() throws Exception {
        LegacyTrackBRequest request = new LegacyTrackBRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                OffsetDateTime.parse("2026-05-14T12:00:10Z"),
                new LegacyEcuSignals(42.0, 69.0, 8.0, 1.56, 6.82, 12.0, 0.5, 5.1, 2.14, 256.47, 45.0),
                new LegacyNodeSignals(3200.0, 78.0, 45.0, 40.0, 45.0, 0.0),
                "SMELL_EXHAUST"
        );

        mockMvc.perform(post("/api/diagnosis/track-b/auto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        verify(diagnosisOrchestrationService, times(1)).handleLegacyTrackBRequest(any(LegacyTrackBRequest.class));
    }

    @Test
    void rejectsInvalidSnapshotPayload() throws Exception {
        String payload = """
                {
                  "vehicleId": "DIESEL-001",
                  "timestamp": "2026-05-14T12:00:00Z",
                  "source": "VIRTUAL_HPC",
                  "scenarioId": "SMELL_EXHAUST",
                  "scenarioLabel": "매캐한 배기가스 냄새",
                  "scenarioActive": true,
                  "snapshotWindowSec": 10,
                  "sampleIntervalSec": 1,
                  "samples": []
                }
                """;

        mockMvc.perform(post("/sensor/data")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(diagnosisOrchestrationService);
    }

    private SimulatorSnapshotRequest sampleRequest(boolean scenarioActive, String scenarioId) {
        return new SimulatorSnapshotRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                scenarioId,
                "매캐한 배기가스 냄새",
                scenarioActive,
                10,
                1,
                List.of(
                        new SimulatorSnapshotSample(
                                0,
                                new SimulatorDrivingState(18420.7, 78, 3200, "D"),
                                new SimulatorEcuGroups(
                                        new EngineEcuSnapshot(42.0, 69.0, 1.56),
                                        new AirIntakeEcuSnapshot(8.03, 45.0, 6.82),
                                        new ExhaustEcuSnapshot(12.0, 0.5, 5.1, 2.14, 256.47)
                                )
                        )
                )
        );
    }
}
