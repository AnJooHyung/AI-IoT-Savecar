package com.savecar.backend.simulator.client;

import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import com.savecar.backend.simulator.dto.EcuWindow;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import java.util.Optional;

public interface SimulatorClient {

    Optional<EcuWindow> requestLatestDiagnosisWindow(ManualDiagnosisRequest request);

    void relayConsoleCommand(ConsoleRelayRequest request);
}
