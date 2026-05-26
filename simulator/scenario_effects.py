from __future__ import annotations

from dataclasses import asdict, dataclass
import logging
from random import Random

from simulator.dataset_loader import BaseSensorRow


logger = logging.getLogger(__name__)


@dataclass
class SensorState:
    engine_rpm: float
    speed_obd: float
    engine_load: float
    throttle_position: float
    voltage: float
    coolant_temp: float
    intake_air_temp: float
    fuel_flow_rate_hour: float
    fuel_flow_rate_minute: float
    fuel_trim_bank_1_long_term: float
    fuel_trim_bank_1_short_term: float
    intake_manifold_pressure: float
    turbo_boost_vacuum: float
    engine_kw: float
    horsepower: float
    g_x: float
    g_y: float
    g_z: float
    acceleration_total: float
    egr_commanded: float
    egr_error: float
    exhaust_pressure_bank1: float
    dpf_bank1_delta_pressure: float
    dpf_bank1_inlet_temp: float
    mass_air_flow_rate: float
    accelerator_pedal_position_d: float

    def to_dict(self) -> dict[str, float]:
        return asdict(self)


def _clamp(value: float, minimum: float, maximum: float) -> float:
    return max(minimum, min(maximum, value))


def base_sensor_state(row: BaseSensorRow) -> SensorState:
    egr_commanded = _clamp(row.throttle_position * 0.58 + row.engine_load * 0.24, 0.0, 100.0)
    egr_error = max(0.0, abs(row.fuel_trim_bank_1_short_term) * 0.08)
    exhaust_pressure_bank1 = max(0.5, row.intake_manifold_pressure * 0.12 + (row.turbo_boost_vacuum + 12.0) * 0.18)
    dpf_bank1_delta_pressure = max(0.2, row.engine_load * 0.032 + row.speed_obd * 0.012)
    dpf_bank1_inlet_temp = max(120.0, row.coolant_temp * 2.2 + row.engine_rpm * 0.032)
    mass_air_flow_rate = max(1.0, row.fuel_flow_rate_hour * 3.1 + row.intake_manifold_pressure * 0.85)

    sensor = SensorState(
        engine_rpm=row.engine_rpm,
        speed_obd=row.speed_obd,
        engine_load=row.engine_load,
        throttle_position=row.throttle_position,
        voltage=row.voltage,
        coolant_temp=row.coolant_temp,
        intake_air_temp=row.intake_air_temp,
        fuel_flow_rate_hour=row.fuel_flow_rate_hour,
        fuel_flow_rate_minute=row.fuel_flow_rate_minute,
        fuel_trim_bank_1_long_term=row.fuel_trim_bank_1_long_term,
        fuel_trim_bank_1_short_term=row.fuel_trim_bank_1_short_term,
        intake_manifold_pressure=row.intake_manifold_pressure,
        turbo_boost_vacuum=row.turbo_boost_vacuum,
        engine_kw=row.engine_kw,
        horsepower=row.horsepower,
        g_x=row.g_x,
        g_y=row.g_y,
        g_z=row.g_z,
        acceleration_total=row.acceleration_total,
        egr_commanded=egr_commanded,
        egr_error=egr_error,
        exhaust_pressure_bank1=exhaust_pressure_bank1,
        dpf_bank1_delta_pressure=dpf_bank1_delta_pressure,
        dpf_bank1_inlet_temp=dpf_bank1_inlet_temp,
        mass_air_flow_rate=mass_air_flow_rate,
        accelerator_pedal_position_d=row.throttle_position,
    )
    logger.info(
        "[SIMULATOR] base sensor generated speed=%s rpm=%s load=%s coolant=%s voltage=%s fuel=%s",
        sensor.speed_obd,
        sensor.engine_rpm,
        sensor.engine_load,
        sensor.coolant_temp,
        sensor.voltage,
        sensor.fuel_flow_rate_hour,
    )
    return sensor


def apply_scenario_effects(
    sensor: SensorState,
    scenario_id: str,
    throttle: int,
    brake: int,
    sample_index: int = 0,
) -> SensorState:
    adjusted = SensorState(**sensor.to_dict())
    random = Random(
        f"{scenario_id}:{throttle}:{brake}:{sample_index}:{int(sensor.engine_rpm)}:{int(sensor.speed_obd)}:{int(sensor.engine_load)}"
    )
    progress = min(1.0, max(0.0, (sample_index + 1) / 10.0))

    if scenario_id == "NORMAL":
        return adjusted

    if scenario_id == "COOLANT_LEAK_OVERHEAT":
        adjusted.coolant_temp = min(114.0, max(adjusted.coolant_temp + 8.0 + progress * 14.0, 100.0 + progress * 6.0))
        adjusted.intake_air_temp += random.uniform(1.0, 3.0)
        adjusted.fuel_flow_rate_hour *= random.uniform(1.02, 1.08)
        adjusted.fuel_flow_rate_minute *= random.uniform(1.02, 1.08)
        return adjusted

    if scenario_id == "BELT_SLIP_VOLTAGE_UNSTABLE":
        adjusted.voltage = _clamp(12.4 - progress * 0.8 + random.uniform(-0.5, 0.25), 11.0, 12.6)
        adjusted.g_x += random.uniform(-1.5, 1.5)
        adjusted.g_y += random.uniform(-1.2, 1.2)
        adjusted.acceleration_total = max(0.0, adjusted.acceleration_total + random.uniform(0.02, 0.25))
        return adjusted

    if scenario_id == "FUEL_SYSTEM_RICH":
        adjusted.fuel_flow_rate_hour *= random.uniform(1.22, 1.5)
        adjusted.fuel_flow_rate_minute *= random.uniform(1.22, 1.5)
        adjusted.fuel_trim_bank_1_short_term += random.uniform(12.0, 28.0)
        adjusted.fuel_trim_bank_1_long_term += random.uniform(5.0, 16.0)
        adjusted.egr_error += random.uniform(1.5, 4.0)
        return adjusted

    if scenario_id == "EXHAUST_INCOMPLETE_COMBUSTION":
        adjusted.engine_load = _clamp(adjusted.engine_load + random.uniform(8.0, 18.0), 0.0, 100.0)
        adjusted.fuel_trim_bank_1_short_term += random.uniform(10.0, 22.0)
        adjusted.engine_kw *= random.uniform(0.62, 0.82)
        adjusted.horsepower *= random.uniform(0.62, 0.82)
        adjusted.fuel_flow_rate_hour *= random.uniform(1.05, 1.18)
        adjusted.fuel_flow_rate_minute *= random.uniform(1.05, 1.18)
        adjusted.exhaust_pressure_bank1 += random.uniform(0.3, 1.1)
        return adjusted

    if scenario_id == "DIESEL_SMOKE_AIR_INTAKE":
        adjusted.engine_load = _clamp(adjusted.engine_load + random.uniform(18.0, 30.0), 0.0, 100.0)
        adjusted.fuel_flow_rate_hour *= random.uniform(1.18, 1.38)
        adjusted.fuel_flow_rate_minute *= random.uniform(1.18, 1.38)
        adjusted.intake_manifold_pressure += random.uniform(-2.2, -0.4)
        adjusted.turbo_boost_vacuum += random.uniform(-2.0, -0.6)
        adjusted.engine_kw *= random.uniform(0.58, 0.78)
        adjusted.horsepower *= random.uniform(0.58, 0.78)
        adjusted.dpf_bank1_delta_pressure += random.uniform(0.4, 1.2)
        return adjusted

    if scenario_id == "BURNING_RUBBER_BELT":
        adjusted.voltage = _clamp(12.5 - progress * 0.5 + random.uniform(-0.6, 0.1), 11.2, 12.8)
        adjusted.g_x += random.uniform(-3.8, 3.8)
        adjusted.g_y += random.uniform(-2.8, 2.8)
        adjusted.g_z += random.uniform(-3.2, 3.2)
        adjusted.acceleration_total = max(0.0, adjusted.acceleration_total + random.uniform(0.15, 0.65))
        adjusted.coolant_temp += random.uniform(1.5, 4.5)
        return adjusted

    return adjusted
