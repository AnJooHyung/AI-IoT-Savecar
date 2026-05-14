package com.savecar.backend.simulator.controller;

import com.savecar.backend.common.ApiPaths;
import com.savecar.backend.simulator.dto.ConsoleRelayRequest;
import com.savecar.backend.simulator.service.ConsoleRelayService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.CONSOLE_BASE)
public class ConsoleRelayController {

    private final ConsoleRelayService consoleRelayService;

    public ConsoleRelayController(ConsoleRelayService consoleRelayService) {
        this.consoleRelayService = consoleRelayService;
    }

    @PostMapping(ApiPaths.CONSOLE_RELAY)
    public ResponseEntity<Void> relayCommand(@Valid @RequestBody ConsoleRelayRequest request) {
        consoleRelayService.relay(request);
        return ResponseEntity.accepted().build();
    }
}
