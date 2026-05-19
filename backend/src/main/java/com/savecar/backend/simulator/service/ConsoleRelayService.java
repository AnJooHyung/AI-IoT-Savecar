package com.savecar.backend.simulator.service;

/**
 * console relay 기능의 추상 계약이다.
 */
import com.savecar.backend.simulator.dto.ConsoleRelayRequest;

public interface ConsoleRelayService {

    void relay(ConsoleRelayRequest request);
}
