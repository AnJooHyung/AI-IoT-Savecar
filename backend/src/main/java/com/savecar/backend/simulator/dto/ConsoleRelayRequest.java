package com.savecar.backend.simulator.dto;

/**
 * backend가 console 명령을 relay할 때 사용하는 입력 모델이다.
 */
import jakarta.validation.constraints.NotBlank;

public record ConsoleRelayRequest(
        @NotBlank String vehicleId,
        @NotBlank String commandType,
        Double throttle,
        Double brake,
        String gear,
        String scenarioAction
) {
}
