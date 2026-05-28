package com.savecar.backend.simulator.client;

import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorBufferStatus;
import com.savecar.backend.simulator.dto.SimulatorDiagnosisWindow;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import java.util.Optional;

/**
 * backend가 simulator 상태를 조회하거나 제어 요청을 위임할 때 사용하는 추상 계약이다.
 */
public interface SimulatorClient {

    Optional<SimulatorLatestControl> getLatestControl();

    Optional<SimulatorDrivingState> getDrivingState();

    Optional<SimulatorBufferStatus> getBufferStatus();

    Optional<SimulatorDiagnosisWindow> getLatestDiagnosisWindow();

    void relayConsoleCommand(ConsoleRelayRequest request);

    default void requestManualDiagnosis(ManualDiagnosisRequest request) {
    }
}
