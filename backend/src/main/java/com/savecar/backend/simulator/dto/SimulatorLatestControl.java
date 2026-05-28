package com.savecar.backend.simulator.dto;

/**
 * simulator가 마지막으로 적용한 제어 명령 상태 조회 응답이다.
 */
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SimulatorLatestControl(
        @NotBlank String vehicleId,
        @NotBlank @Pattern(regexp = "P|R|N|D") String gear,
        @NotBlank String faultScenarioId,
        @NotBlank String scenarioId,
        @NotBlank String scenarioLabel,
        boolean scenarioActive,
        @Min(0) @Max(100) int throttle,
        @Min(0) @Max(100) int brake
) {
}
