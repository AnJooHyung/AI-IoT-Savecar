package com.savecar.backend.simulator.dto;

/**
 * 현재 simulator가 자동 진단 전송 시 사용하는 legacy Track B payload의 ECU 영역이다.
 */
import jakarta.validation.constraints.NotNull;

public record LegacyEcuSignals(
        @NotNull Double engineLoad,
        @NotNull Double engineCoolantTemperature,
        @NotNull Double intakeAirTemperature,
        @NotNull Double fuelFlowRatePerHour,
        @NotNull Double massAirFlowRate,
        @NotNull Double egrCommanded,
        @NotNull Double egrError,
        @NotNull Double exhaustPressureBank1,
        @NotNull Double dpfBank1DeltaPressure,
        @NotNull Double dpfBank1InletTemperature,
        @NotNull Double intakeManifoldPressure
) {
}
