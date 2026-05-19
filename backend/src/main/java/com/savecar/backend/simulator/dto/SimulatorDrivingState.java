package com.savecar.backend.simulator.dto;

/**
 * simulator의 현재 주행 상태 조회 응답이다.
 */
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SimulatorDrivingState(
        @NotNull Double km,
        @NotNull Integer speed,
        @NotNull Integer rpm,
        @NotBlank @Pattern(regexp = "P|R|N|D") String gear
) {
}
