from __future__ import annotations

import csv
from dataclasses import dataclass
import logging
from pathlib import Path


logger = logging.getLogger(__name__)


DATASET_PATH = Path(__file__).resolve().parent.parent / "final_dataset.csv"
PSI_TO_KPA = 6.89476

# Actual CSV column mapping confirmed from final_dataset.csv.
COLUMN_MAP = {
    "engine_rpm": "EngineRPM(RPM)",
    "speed_obd": "Speed(OBD)(KM/h)",
    "engine_load": "EngineLoad(%)",
    "coolant_temp": "EngineCoolantTemperature(°C)",
    "intake_air_temp": "IntakeAirTemperature(°C)",
    "fuel_flow_rate": "FuelFlowRate/Hour(l/hr)",
    "throttle_position": "ThrottlePosition(Manifold)(%)",
    "intake_manifold_pressure": "IntakeManifoldPressure(psi)",
    "timing_advance": "TimingAdvance(°)",
    "turbo_boost": "TurboBoost&VacuumGauge(psi)",
    "voltage": "Voltage(OBDAdapter)(V)",
}

# These requested signals are not present in the CSV and are derived internally.
DERIVED_SIGNALS = {
    "egr_commanded": "derived from throttle_position and engine_load",
    "egr_error": "derived baseline, then scenario adjusted",
    "exhaust_pressure_bank1": "derived from intake_manifold_pressure and engine_load",
    "dpf_bank1_delta_pressure": "derived from engine_load and speed_obd",
    "dpf_bank1_inlet_temp": "derived from coolant_temp and engine_rpm",
    "mass_air_flow_rate": "derived from fuel_flow_rate and speed_obd",
    "accelerator_pedal_position_d": "fallback to throttle_position",
}


def _to_float(value: str | None) -> float | None:
    if value is None:
        return None
    value = value.strip()
    if not value:
        return None
    try:
        return float(value)
    except ValueError:
        return None


@dataclass(frozen=True)
class BaseSensorRow:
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
    feature_values: dict[str, float | None]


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
                    for key, column in COLUMN_MAP.items()
                }

                if values["engine_rpm"] is None or values["speed_obd"] is None:
                    continue

                row = BaseSensorRow(
                    engine_rpm=values["engine_rpm"] or 0.0,
                    speed_obd=values["speed_obd"] or 0.0,
                    engine_load=values["engine_load"] or 0.0,
                    coolant_temp=values["coolant_temp"] or 0.0,
                    intake_air_temp=values["intake_air_temp"] or 0.0,
                    fuel_flow_rate=values["fuel_flow_rate"] or 0.0,
                    throttle_position=values["throttle_position"] or 0.0,
                    intake_manifold_pressure=(values["intake_manifold_pressure"] or 0.0) * PSI_TO_KPA,
                    timing_advance=values["timing_advance"] or 0.0,
                    turbo_boost=values["turbo_boost"] or 0.0,
                    voltage=values["voltage"] or 0.0,
                    feature_values={key.lstrip("\ufeff"): _to_float(value) for key, value in raw_row.items()},
                )
                rows.append(row)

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
            score += abs(row.speed_obd - max(0, throttle * 1.6)) * 0.08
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
            key=lambda index: abs(self.rows[index].engine_rpm - 850) + self.rows[index].speed_obd * 4,
        )

    def _find_neutral_index(self) -> int:
        return min(
            range(len(self.rows)),
            key=lambda index: abs(self.rows[index].engine_rpm - 950) + self.rows[index].speed_obd * 5,
        )
