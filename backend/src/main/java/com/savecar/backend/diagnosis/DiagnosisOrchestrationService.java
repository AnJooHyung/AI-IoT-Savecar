package com.savecar.backend.diagnosis;

import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;

public interface DiagnosisOrchestrationService {

    void handleSimulatorSnapshot(SimulatorSnapshotRequest request);

    void handleLegacyTrackBRequest(LegacyTrackBRequest request);

    void handleManualDiagnosisRequest(ManualDiagnosisRequest request);
}
