package com.savecar.backend.diagnosis;

import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;

public interface DiagnosisOrchestrationService {

    void handleSimulatorSnapshot(SimulatorSnapshotRequest request);
}
