package com.savecar.backend.diagnosis;

import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;

/**
 * Track B 자동 진단과 수동 진단 흐름을 하나로 묶는 서비스 계약이다.
 */
public interface DiagnosisOrchestrationService {

    void handleSimulatorSnapshot(SimulatorSnapshotRequest request);

    void handleLegacyTrackBRequest(LegacyTrackBRequest request);

    String handleManualDiagnosisRequest(ManualDiagnosisRequest request);
}
