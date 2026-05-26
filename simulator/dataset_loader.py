from __future__ import annotations

import csv
from dataclasses import dataclass
import logging
from pathlib import Path


logger = logging.getLogger(__name__)


def _resolve_dataset_path() -> Path:
    project_root = Path(__file__).resolve().parent.parent
    preferred = project_root / "final_dataset (1).csv"
    if preferred.exists():
        return preferred
    fallback = project_root / "final_dataset.csv"
    if fallback.exists():
        return fallback
    return preferred


DATASET_PATH = _resolve_dataset_path()

CANONICAL_FIELDS = {
    "speed_obd": "Speed(OBD)(KM/h)",
    "engine_rpm": "EngineRPM(RPM)",
    "engine_load": "EngineLoad(%)",
    "throttle_position": "ThrottlePosition(Manifold)(%)",
    "voltage": "Voltage(OBDAdapter)(V)",
    "coolant_temp": "EngineCoolantTemperature(°C)",
    "intake_air_temp": "IntakeAirTemperature(°C)",
    "fuel_flow_rate_hour": "FuelFlowRate/Hour(l/hr)",
    "fuel_flow_rate_minute": "FuelFlowRate/Minute(cc/min)",
    "fuel_trim_bank_1_long_term": "FuelTrimBank1LongTerm(%)",
    "fuel_trim_bank_1_short_term": "FuelTrimBank1ShortTerm(%)",
    "intake_manifold_pressure": "IntakeManifoldPressure(psi)",
    "turbo_boost_vacuum": "TurboBoost&VacuumGauge(psi)",
    "engine_kw": "EngineKW(AtTheWheels)(KW)",
    "horsepower": "Horsepower(AtTheWheels)(hp)",
    "g_x": "G(x)",
    "g_y": "G(y)",
    "g_z": "G(z)",
    "acceleration_total": "AccelerationSensor(Total)(g)",
}

LEGACY_COMPAT_SIGNALS = {
    "egr_commanded": "derived from throttle_position and engine_load",
    "egr_error": "derived baseline, then scenario adjusted",
    "exhaust_pressure_bank1": "derived from intake_manifold_pressure, turbo, and engine_load",
    "dpf_bank1_delta_pressure": "derived from engine_load and speed_obd",
    "dpf_bank1_inlet_temp": "derived from coolant_temp and engine_rpm",
    "mass_air_flow_rate": "derived from fuel flow and intake pressure",
    "accelerator_pedal_position_d": "derived from throttle_position",
}


def _to_float(value: str | None) -> float | None:
    if value is None:
        return None
    stripped = value.strip()
    if not stripped:
        return None
    try:
        return float(stripped)
    except ValueError:
        return None


def _coalesce(value: float | None, fallback: float) -> float:
    if value is None:
        return fallback
    return value


@dataclass(frozen=True)
class BaseSensorRow:
    speed_obd: float
    engine_rpm: float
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


class DatasetLoader:
    def __init__(self, dataset_path: Path = DATASET_PATH):
        self.dataset_path = dataset_path
        self.rows = self._load_rows()

    def _load_rows(self) -> list[BaseSensorRow]:
        rows: list[BaseSensorRow] = []
        with self.dataset_path.open("r", encoding="utf-8-sig", newline="") as file:
            reader = csv.DictReader(file)
            for raw_row in reader:
                values = {
                    key: _to_float(raw_row.get(column))
                    for key, column in CANONICAL_FIELDS.items()
                }

                if values["engine_rpm"] is None or values["speed_obd"] is None:
                    continue

                rows.append(
                    BaseSensorRow(
                        speed_obd=max(0.0, values["speed_obd"] or 0.0),
                        engine_rpm=max(0.0, values["engine_rpm"] or 0.0),
                        engine_load=max(0.0, _coalesce(values["engine_load"], 0.0)),
                        throttle_position=max(0.0, _coalesce(values["throttle_position"], 0.0)),
                        voltage=_coalesce(values["voltage"], 13.6),
                        coolant_temp=_coalesce(values["coolant_temp"], 82.0),
                        intake_air_temp=_coalesce(values["intake_air_temp"], 32.0),
                        fuel_flow_rate_hour=max(0.0, _coalesce(values["fuel_flow_rate_hour"], 1.2)),
                        fuel_flow_rate_minute=max(0.0, _coalesce(values["fuel_flow_rate_minute"], 20.0)),
                        fuel_trim_bank_1_long_term=_coalesce(values["fuel_trim_bank_1_long_term"], 0.0),
                        fuel_trim_bank_1_short_term=_coalesce(values["fuel_trim_bank_1_short_term"], 0.0),
                        intake_manifold_pressure=_coalesce(values["intake_manifold_pressure"], 7.0),
                        turbo_boost_vacuum=_coalesce(values["turbo_boost_vacuum"], -7.0),
                        engine_kw=max(0.0, _coalesce(values["engine_kw"], 0.0)),
                        horsepower=max(0.0, _coalesce(values["horsepower"], 0.0)),
                        g_x=_coalesce(values["g_x"], 0.0),
                        g_y=_coalesce(values["g_y"], 0.0),
                        g_z=_coalesce(values["g_z"], 0.0),
                        acceleration_total=max(0.0, _coalesce(values["acceleration_total"], 0.0)),
                    )
                )

        if not rows:
            raise RuntimeError(f"No usable rows loaded from {self.dataset_path}")

        return rows

    def next_row(self, throttle: int, gear: str, current_index: int) -> tuple[BaseSensorRow, int]:
        if gear == "P":
            idle_index = self._find_idle_index()
            row = self.rows[idle_index]
            logger.info(
                "[SIMULATOR] dataset row selected gear=%s throttle=%s current_index=%s selected_index=%s speed=%s rpm=%s load=%s throttle_position=%s",
                gear,
                throttle,
                current_index,
                idle_index,
                row.speed_obd,
                row.engine_rpm,
                row.engine_load,
                row.throttle_position,
            )
            return row, idle_index

        if gear == "N":
            neutral_index = self._find_neutral_index()
            row = self.rows[neutral_index]
            logger.info(
                "[SIMULATOR] dataset row selected gear=%s throttle=%s current_index=%s selected_index=%s speed=%s rpm=%s load=%s throttle_position=%s",
                gear,
                throttle,
                current_index,
                neutral_index,
                row.speed_obd,
                row.engine_rpm,
                row.engine_load,
                row.throttle_position,
            )
            return row, neutral_index

        search_window = min(len(self.rows), 240)
        best_index = current_index % len(self.rows)
        best_score = float("inf")

        for offset in range(search_window):
            index = (current_index + offset) % len(self.rows)
            row = self.rows[index]
            score = abs(row.throttle_position - throttle)
            score += abs(row.speed_obd - max(0.0, throttle * 1.6)) * 0.08
            score += abs(row.engine_load - min(100.0, throttle * 1.4)) * 0.03
            if score < best_score:
                best_index = index
                best_score = score

        next_index = (best_index + 1) % len(self.rows)
        row = self.rows[best_index]
        logger.info(
            "[SIMULATOR] dataset row selected gear=%s throttle=%s current_index=%s selected_index=%s speed=%s rpm=%s load=%s throttle_position=%s",
            gear,
            throttle,
            current_index,
            best_index,
            row.speed_obd,
            row.engine_rpm,
            row.engine_load,
            row.throttle_position,
        )
        return row, next_index

    def _find_idle_index(self) -> int:
        return min(
            range(len(self.rows)),
            key=lambda index: abs(self.rows[index].engine_rpm - 850.0) + self.rows[index].speed_obd * 5.0,
        )

    def _find_neutral_index(self) -> int:
        return min(
            range(len(self.rows)),
            key=lambda index: abs(self.rows[index].engine_rpm - 950.0) + self.rows[index].speed_obd * 6.0,
        )
