package com.savecar.backend.diagnosis;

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

class SimulatorSnapshotMapperTest {

    private final SimulatorSnapshotMapper mapper = new SimulatorSnapshotMapper();

    @Test
    void mapsSnapshotPayloadToAiDiagnosisRequest() {
        SimulatorSnapshotRequest request = new SimulatorSnapshotRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                "SMELL_EXHAUST",
                "매캐한 배기가스 냄새",
                true,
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

        var mapped = mapper.toAiDiagnosisRequest(request);

        assertEquals("DIESEL-001", mapped.vehicleId());
        assertEquals("SMELL_EXHAUST", mapped.scenarioId());
        assertEquals(10, mapped.snapshotWindowSec());
        assertEquals(1, mapped.sampleIntervalSec());
        assertEquals(1, mapped.samples().size());
        assertEquals(3200, mapped.samples().get(0).driving().rpm());
        assertEquals(69.0, mapped.samples().get(0).engineEcu().coolantTemp());
        assertEquals(6.82, mapped.samples().get(0).airIntakeEcu().intakeManifoldPressure());
        assertEquals(256.47, mapped.samples().get(0).exhaustEcu().dpfBank1InletTemp());
    }
}
