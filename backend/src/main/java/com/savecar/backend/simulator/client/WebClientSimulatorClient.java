package com.savecar.backend.simulator.client;

import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorBufferStatus;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class WebClientSimulatorClient implements SimulatorClient {

    private final WebClient simulatorWebClient;
    private final String controlLatestPath;
    private final String drivingStatePath;
    private final String bufferStatusPath;

    public WebClientSimulatorClient(
            @Qualifier("simulatorWebClient") WebClient simulatorWebClient,
            @Value("${savecar.simulator.control-latest-path:/control/latest}") String controlLatestPath,
            @Value("${savecar.simulator.driving-state-path:/simulator/driving-state}") String drivingStatePath,
            @Value("${savecar.simulator.buffer-status-path:/simulator/buffer-status}") String bufferStatusPath
    ) {
        this.simulatorWebClient = simulatorWebClient;
        this.controlLatestPath = controlLatestPath;
        this.drivingStatePath = drivingStatePath;
        this.bufferStatusPath = bufferStatusPath;
    }

    @Override
    public Optional<SimulatorLatestControl> getLatestControl() {
        return simulatorWebClient.get()
                .uri(controlLatestPath)
                .retrieve()
                .bodyToMono(SimulatorLatestControl.class)
                .blockOptional();
    }

    @Override
    public Optional<SimulatorDrivingState> getDrivingState() {
        return simulatorWebClient.get()
                .uri(drivingStatePath)
                .retrieve()
                .bodyToMono(SimulatorDrivingState.class)
                .blockOptional();
    }

    @Override
    public Optional<SimulatorBufferStatus> getBufferStatus() {
        return simulatorWebClient.get()
                .uri(bufferStatusPath)
                .retrieve()
                .bodyToMono(SimulatorBufferStatus.class)
                .blockOptional();
    }

    @Override
    public void relayConsoleCommand(ConsoleRelayRequest request) {
        throw new UnsupportedOperationException("Simulator console relay client skeleton is not implemented yet.");
    }

    @Override
    public void requestManualDiagnosis(ManualDiagnosisRequest request) {
        // Current simulator does not expose a dedicated manual diagnosis request endpoint.
    }
}
