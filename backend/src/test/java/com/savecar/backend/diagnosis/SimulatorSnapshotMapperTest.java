package com.savecar.backend.diagnosis;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.simulator.dto.AirIntakeEcuSnapshot;
import com.savecar.backend.simulator.dto.EngineEcuSnapshot;
import com.savecar.backend.simulator.dto.ExhaustEcuSnapshot;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorEcuGroups;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulatorSnapshotMapperTest {

    private final SimulatorSnapshotMapper mapper = new SimulatorSnapshotMapper();

    @Test
    void mapsSnapshotToAiDiagnosisRequestUsingDrivingStateAndModelFeaturesOnly() {
        SimulatorSnapshotRequest request = new SimulatorSnapshotRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-20T12:00:00Z"),
                "SIMULATOR",
                "EXHAUST_CATALYST_OVERHEAT",
                "배기/촉매 과열",
                true,
                10,
                1,
                List.of(
                        new SimulatorSnapshotSample(
                                0,
                                new SimulatorDrivingState(18420.7, 47, 2176, "D"),
                                new SimulatorEcuGroups(
                                        new EngineEcuSnapshot(29.8, 87.0, 5.6),
                                        new AirIntakeEcuSnapshot(8.0, 45.0, 6.8),
                                        new ExhaustEcuSnapshot(12.0, 15.4, 2.15, 2.4, 256.4)
                                )
                        )
                )
        );

        AiDiagnosisRequest mapped = mapper.toAiDiagnosisRequest(request);

        assertEquals("DIESEL-001", mapped.vehicleId());
        assertEquals("EXHAUST_CATALYST_OVERHEAT", mapped.scenarioId());
        assertEquals(1, mapped.samples().size());
        assertEquals(47, mapped.samples().get(0).driving().speed());
        assertEquals(2176, mapped.samples().get(0).driving().rpm());
        assertTrue(mapped.samples().get(0).modelFeatures().isEmpty());
    }
}
