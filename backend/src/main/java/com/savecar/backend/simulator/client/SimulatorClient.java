package com.savecar.backend.simulator.client;

import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import com.savecar.backend.simulator.dto.SimulatorBufferStatus;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import java.util.Optional;

public interface SimulatorClient {

    Optional<SimulatorLatestControl> getLatestControl();

    Optional<SimulatorDrivingState> getDrivingState();

    Optional<SimulatorBufferStatus> getBufferStatus();

    void relayConsoleCommand(ConsoleRelayRequest request);
}
