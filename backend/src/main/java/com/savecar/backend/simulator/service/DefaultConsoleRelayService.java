package com.savecar.backend.simulator.service;

import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import org.springframework.stereotype.Service;

@Service
public class DefaultConsoleRelayService implements ConsoleRelayService {

    private final SimulatorClient simulatorClient;

    public DefaultConsoleRelayService(SimulatorClient simulatorClient) {
        this.simulatorClient = simulatorClient;
    }

    @Override
    public void relay(ConsoleRelayRequest request) {
        simulatorClient.relayConsoleCommand(request);
    }
}
