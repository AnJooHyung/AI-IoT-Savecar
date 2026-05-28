from __future__ import annotations

from dataclasses import asdict, dataclass
import logging
from random import Random

from simulator.dataset_loader import BaseSensorRow


logger = logging.getLogger(__name__)


def _clamp(value: float, minimum: float, maximum: float) -> float:
    return max(minimum, min(maximum, value))


@dataclass
class SensorState:
    engine_rpm: float
    speed_obd: float
    engine_load: float
    coolant_temp: float
    intake_air_temp: float
    fuel_flow_rate: float
    throttle_position: float
    intake_manifold_pressure: float
    timing_advance: float
    turbo_boost: float
    voltage: float
    egr_commanded: float
    egr_error: float
    exhaust_pressure_bank1: float
    dpf_bank1_delta_pressure: float
    dpf_bank1_inlet_temp: float
    mass_air_flow_rate: float
    accelerator_pedal_position_d: float

    def to_dict(self) -> dict[str, float]:
        return asdict(self)


def base_sensor_state(row: BaseSensorRow) -> SensorState:
    egr_commanded = max(0.0, min(100.0, row.throttle_position * 0.62 + row.engine_load * 0.18))
    egr_error = max(0.0, row.engine_load * 0.04)
    exhaust_pressure_bank1 = max(0.5, row.intake_manifold_pressure * 0.02 + row.engine_load * 0.015)
    dpf_bank1_delta_pressure = max(0.2, row.engine_load * 0.035 + row.speed_obd * 0.012)
    dpf_bank1_inlet_temp = max(120.0, row.coolant_temp * 3.15 + row.engine_rpm * 0.045)
    mass_air_flow_rate = max(1.0, row.fuel_flow_rate * 3.6 + row.speed_obd * 0.18)
    accelerator_pedal_position_d = row.throttle_position

    sensor = SensorState(
        engine_rpm=row.engine_rpm,
        speed_obd=row.speed_obd,
        engine_load=row.engine_load,
        coolant_temp=row.coolant_temp,
        intake_air_temp=row.intake_air_temp,
        fuel_flow_rate=row.fuel_flow_rate,
        throttle_position=row.throttle_position,
        intake_manifold_pressure=row.intake_manifold_pressure,
        timing_advance=row.timing_advance,
        turbo_boost=row.turbo_boost,
        voltage=row.voltage,
        egr_commanded=egr_commanded,
        egr_error=egr_error,
        exhaust_pressure_bank1=exhaust_pressure_bank1,
        dpf_bank1_delta_pressure=dpf_bank1_delta_pressure,
        dpf_bank1_inlet_temp=dpf_bank1_inlet_temp,
        mass_air_flow_rate=mass_air_flow_rate,
        accelerator_pedal_position_d=accelerator_pedal_position_d,
    )
    logger.info(
        "[SIMULATOR] base sensor generated speed=%s rpm=%s load=%s coolant=%s egr_error=%s dpf_delta=%s exhaust_pressure=%s",
        sensor.speed_obd,
        sensor.engine_rpm,
        sensor.engine_load,
        sensor.coolant_temp,
        sensor.egr_error,
        sensor.dpf_bank1_delta_pressure,
        sensor.exhaust_pressure_bank1,
    )
    return sensor


def apply_scenario_effects(sensor: SensorState, scenario_id: str, throttle: int, brake: int, offset_sec: int = 0) -> SensorState:
    adjusted = SensorState(**sensor.to_dict())
    random = Random(
        f"{scenario_id}:{throttle}:{brake}:{int(sensor.engine_rpm)}:{int(sensor.speed_obd)}:{int(sensor.engine_load)}"
    )

    if scenario_id == "NORMAL":
        logger.info("[SIMULATOR] scenario effect skipped scenarioId=NORMAL")
        return adjusted

    window_pattern = [0.20, 0.42, 0.66, 0.90, 0.95, 0.95, 0.74, 0.56, 0.42, 0.30]
    pattern_weight = window_pattern[offset_sec % len(window_pattern)]
    if throttle <= 5:
        pattern_weight *= 0.55
    elif throttle <= 20:
        pattern_weight *= 0.78
    elif throttle <= 40:
        pattern_weight *= 0.92
    else:
        pattern_weight *= 1.0

    if brake >= 40:
        pattern_weight *= 0.72
    elif brake > 0:
        pattern_weight *= 0.88

    if scenario_id == "DPF_BLOCKAGE":
        before = adjusted.to_dict()
        adjusted.engine_load = _clamp(adjusted.engine_load + random.uniform(14.0, 24.0) * pattern_weight, 0.0, 100.0)
        adjusted.fuel_flow_rate *= 1.0 + random.uniform(0.30, 0.46) * pattern_weight
        adjusted.intake_manifold_pressure = _clamp(
            adjusted.intake_manifold_pressure + random.uniform(12.0, 20.0) * pattern_weight, 95.0, 142.0
        )
        adjusted.speed_obd = max(0.0, adjusted.speed_obd - random.uniform(4.0, 9.0) * pattern_weight)
        adjusted.engine_rpm += random.uniform(70.0, 200.0) * pattern_weight
        adjusted.dpf_bank1_delta_pressure += random.uniform(4.8, 8.5) * pattern_weight
        adjusted.exhaust_pressure_bank1 += random.uniform(2.6, 4.8) * pattern_weight
        adjusted.egr_error += random.uniform(5.0, 11.0) * pattern_weight
        adjusted.mass_air_flow_rate *= 1.0 + random.uniform(-0.05, 0.10) * pattern_weight
        adjusted.dpf_bank1_inlet_temp += random.uniform(2.0, 10.0) * pattern_weight
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=DPF_BLOCKAGE dpf=%s->%s exhaust=%s->%s egr_error=%s->%s load=%s->%s",
            before["dpf_bank1_delta_pressure"],
            adjusted.dpf_bank1_delta_pressure,
            before["exhaust_pressure_bank1"],
            adjusted.exhaust_pressure_bank1,
            before["egr_error"],
            adjusted.egr_error,
            before["engine_load"],
            adjusted.engine_load,
        )
        return adjusted

    if scenario_id == "EXHAUST_CATALYST_OVERHEAT":
        before = adjusted.to_dict()
        adjusted.coolant_temp = _clamp(adjusted.coolant_temp + random.uniform(12.0, 20.0) * pattern_weight, 26.0, 120.0)
        adjusted.engine_load = _clamp(adjusted.engine_load + random.uniform(8.0, 14.0) * pattern_weight, 0.0, 100.0)
        adjusted.engine_rpm += random.uniform(300.0, 600.0) * pattern_weight
        adjusted.speed_obd = max(0.0, adjusted.speed_obd - random.uniform(3.0, 8.0) * pattern_weight)
        adjusted.intake_air_temp = _clamp(adjusted.intake_air_temp + random.uniform(10.0, 18.0) * pattern_weight, -20.0, 95.0)
        adjusted.timing_advance += random.uniform(4.0, 9.0) * pattern_weight
        adjusted.turbo_boost += random.uniform(3.0, 7.0) * pattern_weight
        adjusted.fuel_flow_rate += random.uniform(2.0, 3.2) * pattern_weight
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=EXHAUST_CATALYST_OVERHEAT coolant=%s->%s load=%s->%s fuel=%s->%s",
            before["coolant_temp"],
            adjusted.coolant_temp,
            before["engine_load"],
            adjusted.engine_load,
            before["fuel_flow_rate"],
            adjusted.fuel_flow_rate,
        )
        return adjusted

    if scenario_id == "COOLING_DEGRADATION":
        before = adjusted.to_dict()
        thermal_ramp = min(offset_sec, 9) / 9.0
        adjusted.coolant_temp = _clamp(
            adjusted.coolant_temp
            + random.uniform(26.0, 38.0) * pattern_weight
            + random.uniform(12.0, 18.0) * thermal_ramp,
            26.0,
            124.0,
        )
        adjusted.engine_load = _clamp(adjusted.engine_load + random.uniform(4.0, 8.0) * pattern_weight, 0.0, 100.0)
        adjusted.engine_rpm += random.uniform(40.0, 120.0) * pattern_weight
        adjusted.speed_obd = max(0.0, adjusted.speed_obd - random.uniform(2.0, 6.0) * pattern_weight)
        adjusted.intake_air_temp = _clamp(adjusted.intake_air_temp + random.uniform(12.0, 18.0) * pattern_weight, -20.0, 95.0)
        adjusted.voltage = _clamp(adjusted.voltage - random.uniform(0.6, 1.4) * pattern_weight, 9.0, 15.5)
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=COOLING_DEGRADATION coolant=%s->%s load=%s->%s voltage=%s->%s",
            before["coolant_temp"],
            adjusted.coolant_temp,
            before["engine_load"],
            adjusted.engine_load,
            before["voltage"],
            adjusted.voltage,
        )
        return adjusted

    return adjusted
