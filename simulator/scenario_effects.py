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
    exhaust_pressure_bank1 = max(0.5, row.intake_manifold_pressure * 0.14 + row.engine_load * 0.01)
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
    random = Random(f"{scenario_id}:{throttle}:{brake}:{int(sensor.engine_rpm)}")

    if scenario_id == "NORMAL":
        logger.info("[SIMULATOR] scenario effect skipped scenarioId=NORMAL")
        return adjusted

    if scenario_id == "SMELL_EXHAUST":
        before = adjusted.to_dict()
        adjusted.dpf_bank1_delta_pressure *= 1.45
        adjusted.exhaust_pressure_bank1 *= 1.35
        adjusted.egr_error += 12 + throttle * 0.05
        adjusted.dpf_bank1_inlet_temp += 45 + throttle * 0.3
        adjusted.engine_rpm += 80 + throttle * 0.4
        adjusted.speed_obd = max(0.0, adjusted.speed_obd - (4 + brake * 0.4))
        adjusted.fuel_flow_rate *= 1.12
        adjusted.mass_air_flow_rate *= 1.08
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=SMELL_EXHAUST dpf=%s->%s exhaust=%s->%s egr_error=%s->%s rpm=%s->%s speed=%s->%s",
            before["dpf_bank1_delta_pressure"],
            adjusted.dpf_bank1_delta_pressure,
            before["exhaust_pressure_bank1"],
            adjusted.exhaust_pressure_bank1,
            before["egr_error"],
            adjusted.egr_error,
            before["engine_rpm"],
            adjusted.engine_rpm,
            before["speed_obd"],
            adjusted.speed_obd,
        )
        return adjusted

    if scenario_id == "SMELL_BURNING":
        before = adjusted.to_dict()
        adjusted.coolant_temp += 12 + throttle * 0.08
        adjusted.engine_load += 10 + brake * 0.3
        adjusted.engine_rpm += 110 + throttle * 0.25
        adjusted.speed_obd = max(0.0, adjusted.speed_obd - brake * 0.6)
        adjusted.intake_air_temp += 4 + brake * 0.1
        adjusted.fuel_flow_rate *= 1.05
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=SMELL_BURNING coolant=%s->%s engine_load=%s->%s rpm=%s->%s speed=%s->%s",
            before["coolant_temp"],
            adjusted.coolant_temp,
            before["engine_load"],
            adjusted.engine_load,
            before["engine_rpm"],
            adjusted.engine_rpm,
            before["speed_obd"],
            adjusted.speed_obd,
        )
        return adjusted

    if scenario_id == "SMELL_FUEL":
        before = adjusted.to_dict()
        adjusted.fuel_flow_rate *= 1.18 + random.uniform(0.01, 0.04)
        adjusted.engine_rpm += random.uniform(-55, 85)
        adjusted.engine_load += random.uniform(-6, 9)
        adjusted.mass_air_flow_rate *= 0.96 + random.uniform(-0.05, 0.06)
        adjusted.egr_error += random.uniform(4, 10)
        logger.info(
            "[SIMULATOR] scenario effect applied scenarioId=SMELL_FUEL fuel_flow=%s->%s rpm=%s->%s engine_load=%s->%s mass_air_flow=%s->%s",
            before["fuel_flow_rate"],
            adjusted.fuel_flow_rate,
            before["engine_rpm"],
            adjusted.engine_rpm,
            before["engine_load"],
            adjusted.engine_load,
            before["mass_air_flow_rate"],
            adjusted.mass_air_flow_rate,
        )
        return adjusted

    return adjusted
