from __future__ import annotations

from dataclasses import dataclass, field
from datetime import datetime, timezone
import json
import logging
from threading import Lock
from typing import Any, Callable
from urllib import request

from simulator.app_types import (
    BufferStatusResponse,
    ControlAcceptedResponse,
    ControlCommand,
    DrivingStateResponse,
)
from simulator.dataset_loader import DatasetLoader
from simulator.scenario_effects import apply_scenario_effects, base_sensor_state


logger = logging.getLogger(__name__)


SnapshotSender = Callable[[dict[str, Any]], int]


@dataclass
class SimulatorService:
    loader: DatasetLoader
    latest_control: ControlCommand
    backend_sensor_data_url: str
    current_index: int = 0
    km: float = 18420.7
    sample_interval_sec: int = 1
    snapshot_window_sec: int = 10
    sample_buffer: list[dict[str, Any]] = field(default_factory=list)
    last_snapshot_sent_at: str | None = None
    last_send_status: int | None = None
    last_send_error: str | None = None
    last_buffer_scenario_id: str | None = None
    snapshot_sender: SnapshotSender | None = None
    _lock: Lock = field(default_factory=Lock, repr=False)

    def __post_init__(self) -> None:
        if self.snapshot_sender is None:
            self.snapshot_sender = self._send_snapshot_request

    def apply_control(self, payload: ControlCommand) -> ControlAcceptedResponse:
        with self._lock:
            previous = self.latest_control
            scenario_changed = previous.scenarioId != payload.scenarioId
            active_changed = previous.scenarioActive != payload.scenarioActive

            self.latest_control = payload

            if scenario_changed and self.sample_buffer:
                self.sample_buffer.clear()
                logger.info(
                    "[SIMULATOR] scenario changed previous=%s current=%s buffer cleared",
                    previous.scenarioId,
                    payload.scenarioId,
                )
            elif (not payload.scenarioActive or payload.scenarioId == "NORMAL") and (
                self.sample_buffer or active_changed
            ):
                self.sample_buffer.clear()

        logger.info(
            "[SIMULATOR] control updated vehicleId=%s gear=%s scenarioId=%s active=%s throttle=%s brake=%s",
            payload.vehicleId,
            payload.gear,
            payload.scenarioId,
            payload.scenarioActive,
            payload.throttle,
            payload.brake,
        )
        return ControlAcceptedResponse.build_success(payload.vehicleId)

    def get_driving_state(self) -> DrivingStateResponse:
        sample = self.generate_sensor_sample(offset_sec=0)
        driving = sample["driving"]
        result = DrivingStateResponse(
            vehicleId=self.latest_control.vehicleId,
            km=driving["km"],
            speed=driving["speed"],
            rpm=driving["rpm"],
            gear=driving["gear"],
        )
        logger.info(
            "[SIMULATOR] driving-state returned vehicleId=%s scenarioId=%s gear=%s km=%s speed=%s rpm=%s",
            result.vehicleId,
            self.latest_control.scenarioId,
            result.gear,
            result.km,
            result.speed,
            result.rpm,
        )
        return result

    def generate_sensor_sample(self, offset_sec: int) -> dict[str, Any]:
        with self._lock:
            control = self.latest_control
            driving, sensor = self._next_sensor_state_locked(control)

        return {
            "offsetSec": offset_sec,
            "driving": driving,
            "ecuGroups": {
                "engineEcu": {
                    "engineLoad": round(sensor.engine_load, 2),
                    "coolantTemp": round(sensor.coolant_temp, 2),
                    "fuelFlowRate": round(sensor.fuel_flow_rate, 2),
                },
                "airIntakeEcu": {
                    "maf": round(sensor.mass_air_flow_rate, 2),
                    "intakeAirTemp": round(sensor.intake_air_temp, 2),
                    "intakeManifoldPressure": round(sensor.intake_manifold_pressure, 2),
                },
                "exhaustEcu": {
                    "egrCommanded": round(sensor.egr_commanded, 2),
                    "egrError": round(sensor.egr_error, 2),
                    "exhaustPressureBank1": round(sensor.exhaust_pressure_bank1, 2),
                    "dpfBank1DeltaPressure": round(sensor.dpf_bank1_delta_pressure, 2),
                    "dpfBank1InletTemp": round(sensor.dpf_bank1_inlet_temp, 2),
                },
            },
        }

    def sampling_tick(self) -> None:
        with self._lock:
            control = self.latest_control
            if not control.scenarioActive or control.scenarioId == "NORMAL":
                self.sample_buffer.clear()
                self.last_buffer_scenario_id = None
                logger.info(
                    "[SIMULATOR] sampling skipped scenarioActive=%s scenarioId=%s",
                    control.scenarioActive,
                    control.scenarioId,
                )
                return

            if self.last_buffer_scenario_id and self.last_buffer_scenario_id != control.scenarioId:
                self.sample_buffer.clear()
                logger.info(
                    "[SIMULATOR] scenario changed previous=%s current=%s buffer cleared",
                    self.last_buffer_scenario_id,
                    control.scenarioId,
                )

            sample = self._build_sample_locked(offset_sec=len(self.sample_buffer))
            self.sample_buffer.append(sample)
            self.last_buffer_scenario_id = control.scenarioId
            sample_count = len(self.sample_buffer)
            logger.info(
                "[SIMULATOR] sample buffered scenarioId=%s count=%s/%s speed=%s rpm=%s gear=%s",
                control.scenarioId,
                sample_count,
                self.snapshot_window_sec,
                sample["driving"]["speed"],
                sample["driving"]["rpm"],
                sample["driving"]["gear"],
            )

            if sample_count < self.snapshot_window_sec:
                return

            payload = self._build_snapshot_payload_locked(control)
            self.sample_buffer.clear()

        self._send_snapshot_payload(payload)

    def get_buffer_status(self) -> BufferStatusResponse:
        with self._lock:
            control = self.latest_control
            return BufferStatusResponse(
                active=bool(control.scenarioActive and control.scenarioId != "NORMAL"),
                vehicleId=control.vehicleId,
                scenarioId=control.scenarioId,
                scenarioActive=control.scenarioActive,
                sampleCount=len(self.sample_buffer),
                snapshotWindowSec=self.snapshot_window_sec,
                sampleIntervalSec=self.sample_interval_sec,
                backendUrl=self.backend_sensor_data_url,
                lastSnapshotSentAt=self.last_snapshot_sent_at,
                lastSendStatus=self.last_send_status,
                lastSendError=self.last_send_error,
            )

    def _build_sample_locked(self, offset_sec: int) -> dict[str, Any]:
        driving, sensor = self._next_sensor_state_locked(self.latest_control)
        return {
            "offsetSec": offset_sec,
            "driving": driving,
            "ecuGroups": {
                "engineEcu": {
                    "engineLoad": round(sensor.engine_load, 2),
                    "coolantTemp": round(sensor.coolant_temp, 2),
                    "fuelFlowRate": round(sensor.fuel_flow_rate, 2),
                },
                "airIntakeEcu": {
                    "maf": round(sensor.mass_air_flow_rate, 2),
                    "intakeAirTemp": round(sensor.intake_air_temp, 2),
                    "intakeManifoldPressure": round(sensor.intake_manifold_pressure, 2),
                },
                "exhaustEcu": {
                    "egrCommanded": round(sensor.egr_commanded, 2),
                    "egrError": round(sensor.egr_error, 2),
                    "exhaustPressureBank1": round(sensor.exhaust_pressure_bank1, 2),
                    "dpfBank1DeltaPressure": round(sensor.dpf_bank1_delta_pressure, 2),
                    "dpfBank1InletTemp": round(sensor.dpf_bank1_inlet_temp, 2),
                },
            },
        }

    def _next_sensor_state_locked(self, control: ControlCommand) -> tuple[dict[str, Any], Any]:
        if control.gear == "P":
            driving = {
                "km": round(self.km, 2),
                "speed": 0,
                "rpm": 850,
                "gear": control.gear,
            }
            row, self.current_index = self.loader.next_row(0, control.gear, self.current_index)
            sensor = apply_scenario_effects(base_sensor_state(row), control.scenarioId, control.throttle, control.brake)
            sensor.speed_obd = 0.0
            sensor.engine_rpm = 850.0
            logger.info("[SIMULATOR] sample generated gear=P speed=0 rpm=850")
            return driving, sensor

        row, self.current_index = self.loader.next_row(control.throttle, control.gear, self.current_index)
        sensor = apply_scenario_effects(base_sensor_state(row), control.scenarioId, control.throttle, control.brake)

        if control.gear == "N":
            speed = min(5, max(0, round(sensor.speed_obd * 0.15)))
            rpm = max(850, round(sensor.engine_rpm + control.throttle * 0.25))
            driving = {
                "km": round(self.km, 2),
                "speed": speed,
                "rpm": rpm,
                "gear": control.gear,
            }
            sensor.speed_obd = float(speed)
            sensor.engine_rpm = float(rpm)
            return driving, sensor

        speed = max(0, round(sensor.speed_obd - control.brake * 0.45))
        rpm = max(780, round(sensor.engine_rpm + control.throttle * 0.35 - control.brake * 3.2))

        if control.gear == "R":
            speed = min(12, speed)
            rpm = max(850, min(2200, rpm))

        self.km += speed / 3600

        driving = {
            "km": round(self.km, 2),
            "speed": speed,
            "rpm": rpm,
            "gear": control.gear,
        }
        sensor.speed_obd = float(speed)
        sensor.engine_rpm = float(rpm)
        return driving, sensor

    def _build_snapshot_payload_locked(self, control: ControlCommand) -> dict[str, Any]:
        return {
            "vehicleId": control.vehicleId,
            "timestamp": datetime.now(timezone.utc).isoformat(),
            "source": "VIRTUAL_HPC",
            "scenarioId": control.scenarioId,
            "scenarioLabel": control.scenarioLabel,
            "scenarioActive": control.scenarioActive,
            "snapshotWindowSec": self.snapshot_window_sec,
            "sampleIntervalSec": self.sample_interval_sec,
            "samples": list(self.sample_buffer),
        }

    def _send_snapshot_payload(self, payload: dict[str, Any]) -> None:
        logger.info(
            "[SIMULATOR] snapshot sending vehicleId=%s scenarioId=%s samples=%s url=%s",
            payload["vehicleId"],
            payload["scenarioId"],
            len(payload["samples"]),
            self.backend_sensor_data_url,
        )
        try:
            status_code = self.snapshot_sender(payload)
        except Exception as error:
            with self._lock:
                self.last_send_status = None
                self.last_send_error = str(error)
            logger.info(
                "[SIMULATOR] snapshot send failed scenarioId=%s error=%s",
                payload["scenarioId"],
                error,
            )
            return

        with self._lock:
            self.last_snapshot_sent_at = payload["timestamp"]
            self.last_send_status = status_code
            self.last_send_error = None
        logger.info(
            "[SIMULATOR] snapshot sent status_code=%s scenarioId=%s samples=%s",
            status_code,
            payload["scenarioId"],
            len(payload["samples"]),
        )

    def _send_snapshot_request(self, payload: dict[str, Any]) -> int:
        body = json.dumps(payload).encode("utf-8")
        req = request.Request(
            self.backend_sensor_data_url,
            data=body,
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        with request.urlopen(req, timeout=3) as response:
            return response.status
