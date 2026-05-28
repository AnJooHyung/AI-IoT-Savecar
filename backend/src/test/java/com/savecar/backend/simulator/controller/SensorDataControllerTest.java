package com.savecar.backend.simulator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.AirIntakeEcuSnapshot;
import com.savecar.backend.simulator.dto.EcuWindowControlSnapshot;
import com.savecar.backend.simulator.dto.EcuWindowDerivedSignals;
import com.savecar.backend.simulator.dto.EcuWindowRawSignals;
import com.savecar.backend.simulator.dto.EcuWindowRequest;
import com.savecar.backend.simulator.dto.EcuWindowSample;
import com.savecar.backend.simulator.dto.EngineEcuSnapshot;
import com.savecar.backend.simulator.dto.ExhaustEcuSnapshot;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorEcuGroups;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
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
        SimulatorSnapshotRequest request = sampleSnapshotRequest(true, "SMELL_EXHAUST");

        mockMvc.perform(post("/sensor/data")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        verify(diagnosisOrchestrationService, times(1)).handleSimulatorSnapshot(any(SimulatorSnapshotRequest.class));
    }

    @Test
    void acceptsTrackBWindowPayload() throws Exception {
        EcuWindowRequest request = sampleWindow("DIESEL-001", "EXHAUST_CATALYST_OVERHEAT", "2026-05-14T12:00:00Z");

        mockMvc.perform(post("/api/diagnosis/track-b/auto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        verify(diagnosisOrchestrationService, times(1)).handleEcuWindowRequest(any(EcuWindowRequest.class));
    }

    @Test
    void rejectsInvalidSnapshotPayload() throws Exception {
        String payload = """
                {
                  "vehicleId": "DIESEL-001",
                  "timestamp": "2026-05-14T12:00:00Z",
                  "source": "VIRTUAL_HPC",
                  "scenarioId": "SMELL_EXHAUST",
                  "scenarioLabel": "배기가스 냄새",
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

    private SimulatorSnapshotRequest sampleSnapshotRequest(boolean scenarioActive, String scenarioId) {
        return new SimulatorSnapshotRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                scenarioId,
                "배기가스 냄새",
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

    private EcuWindowRequest sampleWindow(String vehicleId, String scenarioTag, String startTime) {
        OffsetDateTime start = OffsetDateTime.parse(startTime);
        return new EcuWindowRequest(
                vehicleId,
                "window-001",
                start,
                start.plusSeconds(9),
                1,
                scenarioTag,
                scenarioTag,
                List.of(),
                List.of(
                        new EcuWindowSample(
                                start,
                                new EcuWindowRawSignals(2200.0, 48.0, 42.0, 90.0, 42.0, 6.8, 35.0, 84.0),
                                new EcuWindowDerivedSignals(18.0, 7.1, 2.8, 3.9, 465.0, 11.2, 33.0),
                                Map.of(),
                                new EcuWindowControlSnapshot("D", 45.0, 0.0)
                        ),
                        new EcuWindowSample(
                                start.plusSeconds(1),
                                new EcuWindowRawSignals(2240.0, 49.0, 43.0, 91.0, 43.0, 7.0, 36.0, 85.0),
                                new EcuWindowDerivedSignals(18.2, 7.3, 2.9, 4.0, 470.0, 11.3, 34.0),
                                Map.of(),
                                new EcuWindowControlSnapshot("D", 45.0, 0.0)
                        )
                )
        );
    }
}
