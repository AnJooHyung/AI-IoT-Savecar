package com.savecar.backend.simulator.service;

/**
 * console relay 기본 구현체다.
 * 실제 relay가 필요해지면 SimulatorClient를 통해 simulator 호출로 연결된다.
 */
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
