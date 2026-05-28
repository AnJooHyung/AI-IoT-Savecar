package com.savecar.backend.simulator.client;

import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorBufferStatus;
import com.savecar.backend.simulator.dto.SimulatorDiagnosisWindow;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
/**
 * simulator의 상태 조회 endpoint를 직접 호출하는 WebClient 구현이다.
 */
public class WebClientSimulatorClient implements SimulatorClient {

    private final WebClient simulatorWebClient;
    private final String controlLatestPath;
    private final String drivingStatePath;
    private final String bufferStatusPath;
    private final String diagnosisWindowLatestPath;

    public WebClientSimulatorClient(
            @Qualifier("simulatorWebClient") WebClient simulatorWebClient,
            @Value("${savecar.simulator.control-latest-path:/control/latest}") String controlLatestPath,
            @Value("${savecar.simulator.driving-state-path:/simulator/driving-state}") String drivingStatePath,
            @Value("${savecar.simulator.buffer-status-path:/simulator/buffer-status}") String bufferStatusPath,
            @Value("${savecar.simulator.diagnosis-window-latest-path:/simulator/diagnosis-window/latest}") String diagnosisWindowLatestPath
    ) {
        this.simulatorWebClient = simulatorWebClient;
        this.controlLatestPath = controlLatestPath;
        this.drivingStatePath = drivingStatePath;
        this.bufferStatusPath = bufferStatusPath;
        this.diagnosisWindowLatestPath = diagnosisWindowLatestPath;
    }

    @Override
    /**
     * simulator가 마지막으로 적용한 제어 상태를 읽어 온다.
     */
    public Optional<SimulatorLatestControl> getLatestControl() {
        return simulatorWebClient.get()
                .uri(controlLatestPath)
                .retrieve()
                .bodyToMono(SimulatorLatestControl.class)
                .blockOptional();
    }

    @Override
    /**
     * 수동 진단 시 현재 속도, rpm, gear를 확인하기 위해 주행 상태를 읽어 온다.
     */
    public Optional<SimulatorDrivingState> getDrivingState() {
        return simulatorWebClient.get()
                .uri(drivingStatePath)
                .retrieve()
                .bodyToMono(SimulatorDrivingState.class)
                .blockOptional();
    }

    @Override
    /**
     * 자동 진단이 어느 정도 쌓였는지 확인할 때 버퍼 상태를 읽어 온다.
     */
    public Optional<SimulatorBufferStatus> getBufferStatus() {
        return simulatorWebClient.get()
                .uri(bufferStatusPath)
                .retrieve()
                .bodyToMono(SimulatorBufferStatus.class)
                .blockOptional();
    }

    @Override
    /**
     * 수동 진단이 사용할 최신 유효 주행 10초 window를 simulator에서 직접 읽어 온다.
     */
    public Optional<SimulatorDiagnosisWindow> getLatestDiagnosisWindow() {
        return simulatorWebClient.get()
                .uri(diagnosisWindowLatestPath)
                .retrieve()
                .bodyToMono(SimulatorDiagnosisWindow.class)
                .blockOptional()
                .filter(SimulatorDiagnosisWindow::available);
    }

    @Override
    /**
     * 현재 local 구조에서는 scenario-control이 simulator를 직접 호출하므로 relay는 비활성 상태다.
     */
    public void relayConsoleCommand(ConsoleRelayRequest request) {
        throw new UnsupportedOperationException("Simulator console relay client skeleton is not implemented yet.");
    }

    @Override
    /**
     * 현재 simulator에는 manual diagnosis 전용 endpoint가 없어 no-op으로 남겨 둔다.
     */
    public void requestManualDiagnosis(ManualDiagnosisRequest request) {
        // Current simulator does not expose a dedicated manual diagnosis request endpoint.
    }
}
