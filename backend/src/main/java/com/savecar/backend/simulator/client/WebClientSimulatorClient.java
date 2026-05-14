package com.savecar.backend.simulator.client;

import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import com.savecar.backend.simulator.dto.EcuWindow;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class WebClientSimulatorClient implements SimulatorClient {

    private final WebClient simulatorWebClient;

    public WebClientSimulatorClient(@Qualifier("simulatorWebClient") WebClient simulatorWebClient) {
        this.simulatorWebClient = simulatorWebClient;
    }

    @Override
    public Optional<EcuWindow> requestLatestDiagnosisWindow(ManualDiagnosisRequest request) {
        throw new UnsupportedOperationException("Simulator manual diagnosis client skeleton is not implemented yet.");
    }

    @Override
    public void relayConsoleCommand(ConsoleRelayRequest request) {
        throw new UnsupportedOperationException("Simulator console relay client skeleton is not implemented yet.");
    }
}
