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
    coolant_temp: float
    intake_air_temp: float
    fuel_flow_rate: float
    throttle_position: float
    intake_manifold_pressure: float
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


def apply_scenario_effects(sensor: SensorState, scenario_id: str, throttle: int, brake: int) -> SensorState:
    adjusted = SensorState(**sensor.to_dict())
    random = Random(
        f"{scenario_id}:{throttle}:{brake}:{int(sensor.engine_rpm)}:{int(sensor.speed_obd)}:{int(sensor.engine_load)}"
    )

    if scenario_id == "NORMAL":
        logger.info("[SIMULATOR] scenario effect skipped scenarioId=NORMAL")
        return adjusted

    if scenario_id == "DPF_BLOCKAGE":
        before = adjusted.to_dict()
        adjusted.dpf_bank1_delta_pressure += random.uniform(2.5, 5.0)
        adjusted.exhaust_pressure_bank1 += random.uniform(1.5, 3.5)
        adjusted.dpf_bank1_inlet_temp += random.uniform(40.0, 90.0)
        adjusted.engine_load = min(100.0, adjusted.engine_load + random.uniform(10.0, 20.0))
        adjusted.egr_error += random.uniform(5.0, 12.0)
        adjusted.mass_air_flow_rate *= random.uniform(0.94, 1.08)
        adjusted.fuel_flow_rate *= random.uniform(1.04, 1.12)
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
        adjusted.dpf_bank1_inlet_temp += random.uniform(120.0, 220.0)
        adjusted.exhaust_pressure_bank1 += random.uniform(0.8, 2.0)
        adjusted.engine_load = min(100.0, adjusted.engine_load + random.uniform(10.0, 25.0))
        adjusted.fuel_flow_rate += random.uniform(1.5, 4.0)
        adjusted.coolant_temp += random.uniform(3.0, 8.0)
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=EXHAUST_CATALYST_OVERHEAT dpf_temp=%s->%s exhaust=%s->%s load=%s->%s",
            before["dpf_bank1_inlet_temp"],
            adjusted.dpf_bank1_inlet_temp,
            before["exhaust_pressure_bank1"],
            adjusted.exhaust_pressure_bank1,
            before["engine_load"],
            adjusted.engine_load,
        )
        return adjusted

    if scenario_id == "COOLING_DEGRADATION":
        before = adjusted.to_dict()
        adjusted.coolant_temp += random.uniform(10.0, 22.0)
        adjusted.engine_load = min(100.0, adjusted.engine_load + random.uniform(10.0, 20.0))
        adjusted.fuel_flow_rate += random.uniform(1.0, 3.0)
        adjusted.intake_air_temp += random.uniform(3.0, 7.0)
        adjusted.dpf_bank1_delta_pressure += random.uniform(0.0, 0.5)
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=COOLING_DEGRADATION coolant=%s->%s load=%s->%s fuel=%s->%s",
            before["coolant_temp"],
            adjusted.coolant_temp,
            before["engine_load"],
            adjusted.engine_load,
            before["fuel_flow_rate"],
            adjusted.fuel_flow_rate,
        )
        return adjusted

    return adjusted
