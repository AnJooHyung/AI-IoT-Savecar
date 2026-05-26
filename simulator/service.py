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
from simulator.scenario_effects import SensorState, apply_scenario_effects, base_sensor_state


logger = logging.getLogger(__name__)


SnapshotSender = Callable[[dict[str, Any]], int]
LightTelemetrySender = Callable[[dict[str, Any]], int]

DRIVING_STATE_BY_GEAR = {
    "P": "PARKED",
    "R": "REVERSING",
    "N": "NEUTRAL",
    "D": "DRIVING",
}


@dataclass
class SimulatorService:
    loader: DatasetLoader
    latest_control: ControlCommand
    backend_sensor_data_url: str
    backend_light_telemetry_url: str
    current_index: int = 0
    km: float = 18420.7
    sample_interval_sec: int = 1
    snapshot_window_sec: int = 10
    sample_buffer: list[dict[str, Any]] = field(default_factory=list)
    last_track_b_snapshot: dict[str, Any] | None = None
    last_snapshot_sent_at: str | None = None
    last_send_status: int | None = None
    last_send_error: str | None = None
    last_light_telemetry_sent_at: str | None = None
    last_light_telemetry_status: int | None = None
    last_light_telemetry_error: str | None = None
    last_buffer_scenario_id: str | None = None
    snapshot_sender: SnapshotSender | None = None
    light_telemetry_sender: LightTelemetrySender | None = None
    _lock: Lock = field(default_factory=Lock, repr=False)

    def __post_init__(self) -> None:
        if self.snapshot_sender is None:
            self.snapshot_sender = self._send_snapshot_request
        if self.light_telemetry_sender is None:
            self.light_telemetry_sender = self._send_light_telemetry_request

    def apply_control(self, payload: ControlCommand) -> ControlAcceptedResponse:
        with self._lock:
            previous = self.latest_control
            scenario_changed = previous.faultScenarioId != payload.faultScenarioId
            gear_changed = previous.gear != payload.gear

            self.latest_control = payload

            if scenario_changed or (gear_changed and payload.gear == "P"):
                self.sample_buffer.clear()
                logger.info(
                    "[SIMULATOR] control buffer cleared previousFault=%s currentFault=%s previousGear=%s currentGear=%s",
                    previous.faultScenarioId,
                    payload.faultScenarioId,
                    previous.gear,
                    payload.gear,
                )

        logger.info(
            "[SIMULATOR] control updated vehicleId=%s gear=%s faultScenarioId=%s scenarioId=%s triggerMode=%s autoDetect=%s throttle=%s brake=%s",
            payload.vehicleId,
            payload.gear,
            payload.faultScenarioId,
            payload.scenarioId,
            payload.triggerMode,
            payload.autoDetectEnabled,
            payload.throttle,
            payload.brake,
        )
        return ControlAcceptedResponse.build_success(payload.vehicleId)

    def get_driving_state(self) -> DrivingStateResponse:
        sample = self.generate_sensor_sample(offset_sec=0)
        sensors = sample["sensors"]
        result = DrivingStateResponse(
            vehicleId=self.latest_control.vehicleId,
            km=self.km,
            speed=int(round(sensors["speedObd"])),
            rpm=int(round(sensors["engineRpm"])),
            gear=self.latest_control.gear,
        )
        logger.info(
            "[SIMULATOR] driving-state returned vehicleId=%s faultScenarioId=%s gear=%s km=%s speed=%s rpm=%s",
            result.vehicleId,
            self.latest_control.faultScenarioId,
            result.gear,
            result.km,
            result.speed,
            result.rpm,
        )
        return result

    def generate_sensor_sample(self, offset_sec: int) -> dict[str, Any]:
        with self._lock:
            return self._build_sample_locked(self.latest_control, offset_sec)

    def sampling_tick(self) -> None:
        with self._lock:
            control = self.latest_control
            sample = self._build_sample_locked(control, len(self.sample_buffer))
            light_telemetry_payload = self._build_light_telemetry_payload_locked(control, sample)

            snapshot_payload = None
            if control.gear == "P":
                self.sample_buffer.clear()
                self.last_buffer_scenario_id = None
                logger.info("[SIM] sampling buffer paused vehicleId=%s reason=gear_P", control.vehicleId)
            else:
                if self.last_buffer_scenario_id and self.last_buffer_scenario_id != control.faultScenarioId:
                    self.sample_buffer.clear()
                    logger.info(
                        "[SIMULATOR] scenario changed previous=%s current=%s buffer cleared",
                        self.last_buffer_scenario_id,
                        control.faultScenarioId,
                    )

                self.sample_buffer.append(sample)
                self.last_buffer_scenario_id = control.faultScenarioId
                sample_count = len(self.sample_buffer)
                logger.info(
                    "[SIMULATOR] sample buffered faultScenarioId=%s gear=%s count=%s/%s speed=%s rpm=%s",
                    control.faultScenarioId,
                    control.gear,
                    sample_count,
                    self.snapshot_window_sec,
                    sample["sensors"]["speedObd"],
                    sample["sensors"]["engineRpm"],
                )

                if sample_count >= self.snapshot_window_sec:
                    self.last_track_b_snapshot = self._build_track_b_snapshot_locked(control)
                    snapshot_payload = self._build_legacy_snapshot_payload_locked(self.last_track_b_snapshot)
                    self.sample_buffer.clear()

        self._send_light_telemetry_payload(light_telemetry_payload)

        if snapshot_payload is not None:
            self._send_snapshot_payload(snapshot_payload)

    def get_buffer_status(self) -> BufferStatusResponse:
        with self._lock:
            control = self.latest_control
            return BufferStatusResponse(
                active=control.gear != "P",
                vehicleId=control.vehicleId,
                scenarioId=control.scenarioId,
                faultScenarioId=control.faultScenarioId,
                scenarioActive=control.scenarioActive,
                sampleCount=len(self.sample_buffer),
                snapshotWindowSec=self.snapshot_window_sec,
                sampleIntervalSec=self.sample_interval_sec,
                backendUrl=self.backend_sensor_data_url,
                lastSnapshotSentAt=self.last_snapshot_sent_at,
                lastSendStatus=self.last_send_status,
                lastSendError=self.last_send_error,
            )

    def _build_sample_locked(self, control: ControlCommand, offset_sec: int) -> dict[str, Any]:
        sample_at = datetime.now(timezone.utc)
        sensor = self._next_sensor_state_locked(control, offset_sec)
        sensors = self._sensor_to_public_dict(sensor, control)
        return {
            "vehicleId": control.vehicleId,
            "timestamp": sample_at.isoformat(),
            "offsetSec": offset_sec,
            "scenarioId": control.scenarioId,
            "faultScenarioId": control.faultScenarioId,
            "gear": control.gear,
            "drivingState": DRIVING_STATE_BY_GEAR[control.gear],
            "symptoms": control.symptoms,
            "triggerMode": control.triggerMode,
            "autoDetectEnabled": control.autoDetectEnabled,
            "sensors": sensors,
        }

    def _next_sensor_state_locked(self, control: ControlCommand, sample_index: int) -> SensorState:
        row, self.current_index = self.loader.next_row(control.throttle, control.gear, self.current_index)
        sensor = base_sensor_state(row)
        sensor = self._apply_driver_input(sensor, control)
        sensor = apply_scenario_effects(
            sensor,
            control.faultScenarioId,
            control.throttle,
            control.brake,
            sample_index=sample_index,
        )

        if control.gear == "P":
            sensor.speed_obd = 0.0
            sensor.engine_rpm = 850.0
            sensor.throttle_position = 0.0
            sensor.accelerator_pedal_position_d = 0.0
            sensor.engine_load = min(sensor.engine_load, 8.0)
            sensor.engine_kw = 0.0
            sensor.horsepower = 0.0
            logger.info("[SIMULATOR] sample generated gear=P speed=0 rpm=850")
            return sensor

        if control.gear == "N":
            sensor.speed_obd = float(min(5, max(0, round(sensor.speed_obd * 0.12 + control.throttle * 0.08))))
            sensor.engine_rpm = float(max(850, round(sensor.engine_rpm + control.throttle * 3.8)))
            return sensor

        speed = max(0.0, sensor.speed_obd - control.brake * 0.45)
        rpm = max(780.0, sensor.engine_rpm + control.throttle * 4.2 - control.brake * 7.0)

        if control.gear == "R":
            speed = min(12.0, speed)
            rpm = min(2200.0, max(850.0, rpm))

        if control.gear == "D":
            self.km += max(0.0, speed) / 3600

        sensor.speed_obd = float(round(speed, 2))
        sensor.engine_rpm = float(round(rpm, 2))
        return sensor

    def _apply_driver_input(self, sensor: SensorState, control: ControlCommand) -> SensorState:
        sensor.throttle_position = self._clamp(sensor.throttle_position * 0.35 + control.throttle * 0.65, 0.0, 100.0)
        sensor.accelerator_pedal_position_d = self._clamp(control.throttle * 0.92 - control.brake * 0.08, 0.0, 100.0)
        sensor.engine_load = self._clamp(sensor.engine_load + control.throttle * 0.32 - control.brake * 0.18, 0.0, 100.0)
        sensor.fuel_flow_rate_hour = max(0.4, sensor.fuel_flow_rate_hour + control.throttle * 0.03 - control.brake * 0.006)
        sensor.fuel_flow_rate_minute = max(8.0, sensor.fuel_flow_rate_minute + control.throttle * 0.52 - control.brake * 0.11)
        sensor.mass_air_flow_rate = max(1.0, sensor.mass_air_flow_rate + control.throttle * 0.12 - control.brake * 0.04)
        sensor.intake_manifold_pressure = self._clamp(sensor.intake_manifold_pressure + control.throttle * 0.05 - control.brake * 0.03, 0.0, 20.0)
        sensor.turbo_boost_vacuum = self._clamp(sensor.turbo_boost_vacuum + control.throttle * 0.04 - control.brake * 0.03, -15.0, 8.0)
        sensor.engine_kw = max(0.0, sensor.engine_kw + control.throttle * 0.18 - control.brake * 0.15)
        sensor.horsepower = max(0.0, sensor.horsepower + control.throttle * 0.24 - control.brake * 0.18)
        sensor.voltage = self._clamp(sensor.voltage - control.throttle * 0.003 + control.brake * 0.001, 11.0, 14.8)
        sensor.coolant_temp = min(120.0, sensor.coolant_temp + control.throttle * 0.02)
        sensor.egr_commanded = self._clamp(sensor.throttle_position * 0.56 + sensor.engine_load * 0.24, 0.0, 100.0)
        sensor.egr_error = max(0.0, abs(sensor.fuel_trim_bank_1_short_term) * 0.08)
        sensor.exhaust_pressure_bank1 = max(0.5, sensor.intake_manifold_pressure * 0.12 + (sensor.turbo_boost_vacuum + 12.0) * 0.18)
        sensor.dpf_bank1_delta_pressure = max(0.2, sensor.engine_load * 0.032 + sensor.speed_obd * 0.012)
        sensor.dpf_bank1_inlet_temp = max(120.0, sensor.coolant_temp * 2.2 + sensor.engine_rpm * 0.032)
        return sensor

    def _build_track_b_snapshot_locked(self, control: ControlCommand) -> dict[str, Any]:
        return {
            "vehicleId": control.vehicleId,
            "timestamp": self.sample_buffer[-1]["timestamp"],
            "source": "SIMULATOR_BASELINE_DATASET",
            "scenarioId": control.scenarioId,
            "scenarioLabel": control.scenarioLabel,
            "scenarioActive": control.scenarioActive,
            "snapshotWindowSec": self.snapshot_window_sec,
            "sampleIntervalSec": self.sample_interval_sec,
            "samples": list(self.sample_buffer),
        }

    def _build_legacy_snapshot_payload_locked(self, track_b_snapshot: dict[str, Any]) -> dict[str, Any]:
        samples = list(track_b_snapshot["samples"])
        latest_sensors = samples[-1]["sensors"]
        averaged_sensors = {
            key: round(sum(sample["sensors"][key] for sample in samples) / len(samples), 2)
            for key in latest_sensors
            if isinstance(latest_sensors[key], (int, float))
        }
        return {
            "vehicleId": track_b_snapshot["vehicleId"],
            "windowStart": samples[0]["timestamp"],
            "windowEnd": samples[-1]["timestamp"],
            "symptoms": list(samples[-1]["symptoms"]),
            "ecuSignals": {
                "engineLoad": averaged_sensors["engineLoad"],
                "engineCoolantTemperature": averaged_sensors["engineCoolantTemperature"],
                "intakeAirTemperature": averaged_sensors["intakeAirTemperature"],
                "fuelFlowRatePerHour": averaged_sensors["fuelFlowRatePerHour"],
                "massAirFlowRate": averaged_sensors["massAirFlowRate"],
                "egrCommanded": averaged_sensors["egrCommanded"],
                "egrError": averaged_sensors["egrError"],
                "exhaustPressureBank1": averaged_sensors["exhaustPressureBank1"],
                "dpfBank1DeltaPressure": averaged_sensors["dpfBank1DeltaPressure"],
                "dpfBank1InletTemperature": averaged_sensors["dpfBank1InletTemperature"],
                "intakeManifoldPressure": averaged_sensors["intakeManifoldPressure"],
            },
            "nodeSignals": {
                "engineRpm": latest_sensors["engineRpm"],
                "speedObd": latest_sensors["speedObd"],
                "throttlePosition": latest_sensors["throttlePosition"],
                "acceleratorPedalPositionD": latest_sensors["acceleratorPedalPositionD"],
                "throttle": latest_sensors["driverThrottle"],
                "brake": latest_sensors["driverBrake"],
            },
            "scenarioTag": samples[-1]["faultScenarioId"],
        }

    def _build_light_telemetry_payload_locked(self, control: ControlCommand, sample: dict[str, Any]) -> dict[str, Any]:
        sensors = sample["sensors"]
        return {
            "vehicleId": control.vehicleId,
            "speedKmh": int(round(sensors["speedObd"])),
            "rpm": int(round(sensors["engineRpm"])),
            "gear": control.gear,
        }

    def _send_light_telemetry_payload(self, payload: dict[str, Any]) -> None:
        logger.info(
            "[SIM] sending Track A light telemetry vehicleId=%s speed=%s rpm=%s gear=%s url=%s",
            payload["vehicleId"],
            payload["speedKmh"],
            payload["rpm"],
            payload["gear"],
            self.backend_light_telemetry_url,
        )
        try:
            status_code = self.light_telemetry_sender(payload)
        except Exception as error:
            with self._lock:
                self.last_light_telemetry_status = None
                self.last_light_telemetry_error = str(error)
            logger.info("[SIMULATOR] Track A telemetry send failed vehicleId=%s error=%s", payload["vehicleId"], error)
            return

        with self._lock:
            self.last_light_telemetry_sent_at = datetime.now(timezone.utc).isoformat()
            self.last_light_telemetry_status = status_code
            self.last_light_telemetry_error = None
        logger.info("[SIM] Track A light telemetry sent vehicleId=%s response_status=%s", payload["vehicleId"], status_code)

    def _send_snapshot_payload(self, payload: dict[str, Any]) -> None:
        logger.info(
            "[SIM] sending automatic Track B window to backend scenarioId=%s sampleCount=%s url=%s",
            payload["scenarioTag"],
            self.snapshot_window_sec,
            self.backend_sensor_data_url,
        )
        try:
            status_code = self.snapshot_sender(payload)
        except Exception as error:
            with self._lock:
                self.last_send_status = None
                self.last_send_error = str(error)
            logger.info("[SIMULATOR] window send failed scenarioId=%s error=%s", payload["scenarioTag"], error)
            return

        with self._lock:
            self.last_snapshot_sent_at = payload["windowEnd"]
            self.last_send_status = status_code
            self.last_send_error = None
        logger.info(
            "[SIM] 10 samples window sent to backend scenarioId=%s gear=%s sampleCount=%s response_status=%s",
            payload["scenarioTag"],
            self.latest_control.gear,
            self.snapshot_window_sec,
            status_code,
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

    def _send_light_telemetry_request(self, payload: dict[str, Any]) -> int:
        body = json.dumps(payload).encode("utf-8")
        req = request.Request(
            self.backend_light_telemetry_url,
            data=body,
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        with request.urlopen(req, timeout=3) as response:
            return response.status

    @staticmethod
    def _sensor_to_public_dict(sensor: SensorState, control: ControlCommand) -> dict[str, float]:
        return {
            "engineRpm": round(sensor.engine_rpm, 2),
            "speedObd": round(sensor.speed_obd, 2),
            "throttlePosition": round(sensor.throttle_position, 2),
            "acceleratorPedalPositionD": round(sensor.accelerator_pedal_position_d, 2),
            "driverThrottle": float(control.throttle),
            "driverBrake": float(control.brake),
            "engineLoad": round(sensor.engine_load, 2),
            "voltageObdAdapter": round(sensor.voltage, 2),
            "engineCoolantTemperature": round(sensor.coolant_temp, 2),
            "intakeAirTemperature": round(sensor.intake_air_temp, 2),
            "fuelFlowRatePerHour": round(sensor.fuel_flow_rate_hour, 2),
            "fuelFlowRatePerMinute": round(sensor.fuel_flow_rate_minute, 2),
            "fuelTrimBank1LongTerm": round(sensor.fuel_trim_bank_1_long_term, 2),
            "fuelTrimBank1ShortTerm": round(sensor.fuel_trim_bank_1_short_term, 2),
            "engineKwAtTheWheels": round(sensor.engine_kw, 2),
            "horsepowerAtTheWheels": round(sensor.horsepower, 2),
            "intakeManifoldPressure": round(sensor.intake_manifold_pressure, 2),
            "turboBoostVacuumGauge": round(sensor.turbo_boost_vacuum, 2),
            "gX": round(sensor.g_x, 2),
            "gY": round(sensor.g_y, 2),
            "gZ": round(sensor.g_z, 2),
            "accelerationSensorTotal": round(sensor.acceleration_total, 2),
            "massAirFlowRate": round(sensor.mass_air_flow_rate, 2),
            "egrCommanded": round(sensor.egr_commanded, 2),
            "egrError": round(sensor.egr_error, 2),
            "exhaustPressureBank1": round(sensor.exhaust_pressure_bank1, 2),
            "dpfBank1DeltaPressure": round(sensor.dpf_bank1_delta_pressure, 2),
            "dpfBank1InletTemperature": round(sensor.dpf_bank1_inlet_temp, 2),
        }

    @staticmethod
    def _clamp(value: float, minimum: float, maximum: float) -> float:
        return max(minimum, min(maximum, value))
