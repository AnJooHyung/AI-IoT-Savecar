from __future__ import annotations

from dataclasses import dataclass, field
from datetime import datetime, timezone
import json
import logging
from threading import Lock
from typing import Any, Callable
from urllib import request
from uuid import uuid4

from simulator.app_types import (
    BufferStatusResponse,
    ControlAcceptedResponse,
    ControlCommand,
    DiagnosisWindowResponse,
    DrivingStateResponse,
)
from simulator.dataset_loader import DatasetLoader, PSI_TO_KPA
from simulator.scenario_effects import SensorState, apply_scenario_effects, base_sensor_state


logger = logging.getLogger(__name__)

AI_FEATURE_COOLANT = "EngineCoolantTemperature(\u00B0C)"
AI_FEATURE_INTAKE_AIR = "IntakeAirTemperature(\u00B0C)"
AI_FEATURE_TIMING_ADVANCE = "TimingAdvance(\u00B0)"
AI_FEATURE_ENGINE_LOAD = "EngineLoad(%)"
AI_FEATURE_ENGINE_RPM = "EngineRPM(RPM)"
AI_FEATURE_FUEL_HOUR = "FuelFlowRate/Hour(l/hr)"
AI_FEATURE_FUEL_MINUTE = "FuelFlowRate/Minute(cc/min)"
AI_FEATURE_MANIFOLD = "IntakeManifoldPressure(psi)"
AI_FEATURE_TURBO = "TurboBoost&VacuumGauge(psi)"
AI_FEATURE_SPEED = "Speed(OBD)(KM/h)"
AI_FEATURE_ENGINE_KW = "EngineKW(AtTheWheels)(KW)"
AI_FEATURE_HORSEPOWER = "Horsepower(AtTheWheels)(hp)"
AI_FEATURE_VOLTAGE = "Voltage(OBDAdapter)(V)"
AI_FEATURE_GPS_DIFF = "GPSvsOBDSpeedDifference(KM/h)"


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
    last_snapshot_sent_at: str | None = None
    last_send_status: int | None = None
    last_send_error: str | None = None
    last_light_telemetry_sent_at: str | None = None
    last_light_telemetry_status: int | None = None
    last_light_telemetry_error: str | None = None
    last_buffer_scenario_id: str | None = None
    last_completed_driving_window: dict[str, Any] | None = None
    last_completed_driving_window_captured_at: str | None = None
    last_completed_driving_window_gear: str | None = None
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
        logger.debug(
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
            control = self.latest_control
            return self._build_sample_locked(control, offset_sec)

    def sampling_tick(self) -> None:
        # Every second the simulator produces Track A light telemetry.
        # Track B keeps the full 10-second raw/derived sample sequence.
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
                logger.debug(
                    "[SIMULATOR] sample buffered faultScenarioId=%s gear=%s count=%s/%s speed=%s rpm=%s",
                    control.faultScenarioId,
                    control.gear,
                    sample_count,
                    self.snapshot_window_sec,
                    sample["sensors"]["speedObd"],
                    sample["sensors"]["engineRpm"],
                )

                if sample_count >= self.snapshot_window_sec:
                    snapshot_payload = self._build_window_payload_locked(control)
                    self.last_completed_driving_window = snapshot_payload
                    self.last_completed_driving_window_captured_at = snapshot_payload["windowEnd"]
                    self.last_completed_driving_window_gear = control.gear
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

    def get_latest_diagnosis_window(self) -> DiagnosisWindowResponse:
        with self._lock:
            if self.last_completed_driving_window is None:
                return DiagnosisWindowResponse(
                    available=False,
                    window=None,
                    capturedAt=None,
                    gearAtCapture=None,
                )

            return DiagnosisWindowResponse(
                available=True,
                window=self.last_completed_driving_window,
                capturedAt=self.last_completed_driving_window_captured_at,
                gearAtCapture=self.last_completed_driving_window_gear,
            )

    def _build_sample_locked(self, control: ControlCommand, offset_sec: int) -> dict[str, Any]:
        sample_at = datetime.now(timezone.utc)
        row, self.current_index = self.loader.next_row(control.throttle, control.gear, self.current_index)
        sensor = self._next_sensor_state_locked(row, control, offset_sec)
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
            "sensors": self._sensor_to_public_dict(sensor),
            "aiFeatures": self._build_ai_feature_payload(row, sensor, control, offset_sec),
        }

    def _next_sensor_state_locked(self, row, control: ControlCommand, offset_sec: int) -> SensorState:
        sensor = base_sensor_state(row)
        sensor = self._apply_driver_input(sensor, control)
        # faultScenarioId is the only input that changes the sensor anomaly pattern.
        # symptoms remain metadata and must not affect sensor generation.
        sensor = apply_scenario_effects(sensor, control.faultScenarioId, control.throttle, control.brake, offset_sec)

        if control.gear == "P":
            sensor.speed_obd = 0.0
            sensor.engine_rpm = 850.0
            sensor.throttle_position = 0.0
            sensor.accelerator_pedal_position_d = 0.0
            sensor.engine_load = min(sensor.engine_load, 8.0)
            logger.debug("[SIMULATOR] sample generated gear=P speed=0 rpm=850")
            return sensor

        if control.gear == "N":
            sensor.speed_obd = float(min(5, max(0, round(sensor.speed_obd * 0.12 + control.throttle * 0.08))))
            sensor.engine_rpm = float(max(850, round(sensor.engine_rpm + control.throttle * 3.8)))
            return sensor

        speed = max(0, sensor.speed_obd - control.brake * 0.45)
        rpm = max(780, sensor.engine_rpm + control.throttle * 4.2 - control.brake * 7.0)

        if control.gear == "R":
            speed = min(12.0, speed)
            rpm = min(2200.0, max(850.0, rpm))

        if control.gear == "D":
            self.km += max(0.0, speed) / 3600

        sensor.speed_obd = float(round(speed, 2))
        sensor.engine_rpm = float(round(rpm, 2))
        return sensor

    def _build_ai_feature_payload(
        self,
        row,
        sensor: SensorState,
        control: ControlCommand,
        offset_sec: int,
    ) -> dict[str, float | None]:
        features = dict(row.feature_values)

        self._assign_feature(features, "EngineCoolantTemperature(", sensor.coolant_temp)
        self._assign_feature(features, "EngineLoad(%)", sensor.engine_load)
        self._assign_feature(features, "EngineRPM(RPM)", sensor.engine_rpm)
        self._assign_feature(features, "FuelFlowRate/Hour(l/hr)", sensor.fuel_flow_rate)
        self._assign_feature(features, "FuelFlowRate/Minute(cc/min)", sensor.fuel_flow_rate * 1000.0 / 60.0)
        self._assign_feature(features, "IntakeAirTemperature(", sensor.intake_air_temp)
        self._assign_feature(features, "IntakeManifoldPressure(psi)", sensor.intake_manifold_pressure / PSI_TO_KPA)
        self._assign_feature(features, "ThrottlePosition(Manifold)(%)", sensor.throttle_position)
        self._assign_feature(features, "Speed(OBD)(KM/h)", sensor.speed_obd)
        self._assign_feature(features, "TurboBoost&VacuumGauge(psi)", (sensor.intake_manifold_pressure / PSI_TO_KPA) - 14.7)

        kw_value = max(0.0, sensor.engine_load * sensor.engine_rpm / 9000.0)
        self._assign_feature(features, "EngineKW(AtTheWheels)(KW)", kw_value)
        self._assign_feature(features, "Horsepower(AtTheWheels)(hp)", kw_value * 1.34102209)
        self._apply_ai_scenario_overrides(features, control.faultScenarioId, offset_sec)
        return features

    def _apply_ai_scenario_overrides(
        self,
        features: dict[str, float | None],
        scenario_id: str,
        offset_sec: int,
    ) -> None:
        window_pattern = [0.20, 0.42, 0.66, 0.90, 1.00, 1.00, 0.78, 0.58, 0.44, 0.32]
        weight = window_pattern[offset_sec % len(window_pattern)]

        if scenario_id == "NORMAL":
            return

        if scenario_id == "DPF_BLOCKAGE":
            self._set_feature(features, AI_FEATURE_ENGINE_LOAD, 1200.0 + 600.0 * weight)
            self._set_feature(features, AI_FEATURE_FUEL_HOUR, 900.0 + 500.0 * weight)
            self._set_feature(features, AI_FEATURE_FUEL_MINUTE, self._feature_value(features, AI_FEATURE_FUEL_HOUR) * 1000.0 / 60.0)
            self._set_feature(features, AI_FEATURE_MANIFOLD, 1400.0 + 500.0 * weight)
            self._set_feature(features, AI_FEATURE_TURBO, 1500.0 + 450.0 * weight)
            self._set_feature(features, AI_FEATURE_SPEED, max(0.0, 4.0 - 3.0 * weight))
            self._set_feature(features, AI_FEATURE_ENGINE_KW, 1000.0 + 400.0 * weight)
            self._set_feature(features, AI_FEATURE_HORSEPOWER, self._feature_value(features, AI_FEATURE_ENGINE_KW) * 1.34102209)
            self._clamp_feature(features, AI_FEATURE_COOLANT, self._feature_value(features, AI_FEATURE_COOLANT), self._feature_value(features, AI_FEATURE_COOLANT) + 3.0)
            self._clamp_feature(features, AI_FEATURE_INTAKE_AIR, self._feature_value(features, AI_FEATURE_INTAKE_AIR), self._feature_value(features, AI_FEATURE_INTAKE_AIR) + 3.0)
            return

        if scenario_id == "EXHAUST_CATALYST_OVERHEAT":
            self._set_feature(features, AI_FEATURE_COOLANT, 1500.0 + 500.0 * weight)
            self._set_feature(features, AI_FEATURE_TIMING_ADVANCE, 1300.0 + 500.0 * weight)
            self._set_feature(features, AI_FEATURE_ENGINE_RPM, 5000.0 + 1500.0 * weight)
            self._set_feature(features, AI_FEATURE_ENGINE_LOAD, 700.0 + 300.0 * weight)
            self._set_feature(features, AI_FEATURE_FUEL_HOUR, 650.0 + 250.0 * weight)
            self._set_feature(features, AI_FEATURE_FUEL_MINUTE, self._feature_value(features, AI_FEATURE_FUEL_HOUR) * 1000.0 / 60.0)
            self._set_feature(features, AI_FEATURE_ENGINE_KW, 1100.0 + 500.0 * weight)
            self._set_feature(features, AI_FEATURE_HORSEPOWER, self._feature_value(features, AI_FEATURE_ENGINE_KW) * 1.34102209)
            self._set_feature(features, AI_FEATURE_INTAKE_AIR, 1000.0 + 400.0 * weight)
            self._set_feature(features, AI_FEATURE_TURBO, 180.0 + 50.0 * weight)
            self._set_feature(features, AI_FEATURE_MANIFOLD, 70.0 + 30.0 * weight)
            self._set_feature(features, AI_FEATURE_SPEED, max(0.0, 18.0 - 6.0 * weight))
            return

        if scenario_id == "COOLING_DEGRADATION":
            thermal_ramp = min(offset_sec, 9) / 9.0
            self._set_feature(features, AI_FEATURE_COOLANT, 1800.0 + 600.0 * weight + 250.0 * thermal_ramp)
            self._set_feature(features, AI_FEATURE_INTAKE_AIR, 1400.0 + 500.0 * weight)
            self._set_feature(features, AI_FEATURE_VOLTAGE, max(0.0, 1.0 - 0.6 * weight))
            self._set_feature(features, AI_FEATURE_GPS_DIFF, 1500.0 + 500.0 * weight)
            self._set_feature(features, AI_FEATURE_ENGINE_LOAD, 220.0 + 80.0 * weight)
            self._set_feature(features, AI_FEATURE_ENGINE_RPM, 900.0 + 250.0 * weight)
            return

    @staticmethod
    def _feature_value(features: dict[str, float | None], key: str) -> float:
        value = features.get(key)
        return 0.0 if value is None else float(value)

    @staticmethod
    def _set_feature(features: dict[str, float | None], key: str, value: float) -> None:
        if key in features:
            features[key] = float(round(value, 4))

    def _bump_feature(self, features: dict[str, float | None], key: str, minimum: float, maximum: float, weight: float) -> None:
        if key not in features:
            return
        current = self._feature_value(features, key)
        self._set_feature(features, key, current + ((minimum + maximum) / 2.0) * weight)

    def _multiply_feature(self, features: dict[str, float | None], key: str, minimum: float, maximum: float, weight: float) -> None:
        if key not in features:
            return
        factor = 1.0 + (((minimum + maximum) / 2.0) - 1.0) * weight
        self._set_feature(features, key, self._feature_value(features, key) * factor)

    def _drop_feature(self, features: dict[str, float | None], key: str, minimum: float, maximum: float, weight: float) -> None:
        if key not in features:
            return
        current = self._feature_value(features, key)
        self._set_feature(features, key, max(0.0, current - ((minimum + maximum) / 2.0) * weight))

    def _clamp_feature(self, features: dict[str, float | None], key: str, minimum: float, maximum: float) -> None:
        if key not in features:
            return
        self._set_feature(features, key, self._clamp(self._feature_value(features, key), minimum, maximum))

    def _apply_driver_input(self, sensor: SensorState, control: ControlCommand) -> SensorState:
        sensor.throttle_position = self._clamp(sensor.throttle_position * 0.35 + control.throttle * 0.65, 0.0, 100.0)
        sensor.accelerator_pedal_position_d = self._clamp(
            control.throttle * 0.92 - control.brake * 0.08,
            0.0,
            100.0,
        )
        sensor.engine_load = self._clamp(
            sensor.engine_load + control.throttle * 0.32 - control.brake * 0.18,
            0.0,
            100.0,
        )
        sensor.fuel_flow_rate = max(0.4, sensor.fuel_flow_rate + control.throttle * 0.02 - control.brake * 0.006)
        sensor.mass_air_flow_rate = max(1.0, sensor.mass_air_flow_rate + control.throttle * 0.12 - control.brake * 0.04)
        sensor.intake_manifold_pressure = self._clamp(
            sensor.intake_manifold_pressure + control.throttle * 0.45 - control.brake * 0.15,
            95.0,
            140.0,
        )
        return sensor

    def _build_window_payload_locked(self, control: ControlCommand) -> dict[str, Any]:
        samples = list(self.sample_buffer)
        window_start = samples[0]["timestamp"]
        window_end = samples[-1]["timestamp"]

        return {
            "vehicleId": control.vehicleId,
            "windowId": str(uuid4()),
            "windowStart": window_start,
            "windowEnd": window_end,
            "sampleIntervalSec": self.sample_interval_sec,
            "scenarioTag": control.faultScenarioId,
            "faultScenarioId": control.faultScenarioId,
            "symptoms": list(control.symptoms),
            "samples": [
                {
                    "timestamp": sample["timestamp"],
                    "rawSignals": {
                        "engineRpm": sample["sensors"]["engineRpm"],
                        "speedObd": sample["sensors"]["speedObd"],
                        "engineLoad": sample["sensors"]["engineLoad"],
                        "engineCoolantTemperature": sample["sensors"]["engineCoolantTemperature"],
                        "intakeAirTemperature": sample["sensors"]["intakeAirTemperature"],
                        "fuelFlowRatePerHour": sample["sensors"]["fuelFlowRatePerHour"],
                        "throttlePosition": sample["sensors"]["throttlePosition"],
                        "intakeManifoldPressure": sample["sensors"]["intakeManifoldPressure"],
                    },
                    "derivedSignals": {
                        "egrCommanded": sample["sensors"]["egrCommanded"],
                        "egrError": sample["sensors"]["egrError"],
                        "exhaustPressureBank1": sample["sensors"]["exhaustPressureBank1"],
                        "dpfBank1DeltaPressure": sample["sensors"]["dpfBank1DeltaPressure"],
                        "dpfBank1InletTemperature": sample["sensors"]["dpfBank1InletTemperature"],
                        "massAirFlowRate": sample["sensors"]["massAirFlowRate"],
                        "acceleratorPedalPositionD": sample["sensors"]["acceleratorPedalPositionD"],
                    },
                    "aiFeatures": sample["aiFeatures"],
                    "control": {
                        "gear": sample["gear"],
                        "throttle": float(control.throttle),
                        "brake": float(control.brake),
                    },
                }
                for sample in samples
            ],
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
        logger.debug(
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
            logger.warning(
                "[SIMULATOR] Track A telemetry send failed vehicleId=%s error=%s",
                payload["vehicleId"],
                error,
            )
            return

        with self._lock:
            self.last_light_telemetry_sent_at = datetime.now(timezone.utc).isoformat()
            self.last_light_telemetry_status = status_code
            self.last_light_telemetry_error = None
        logger.debug(
            "[SIM] Track A light telemetry sent vehicleId=%s response_status=%s",
            payload["vehicleId"],
            status_code,
        )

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
            logger.warning(
                "[SIMULATOR] window send failed scenarioId=%s error=%s",
                payload["scenarioTag"],
                error,
            )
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
    def _sensor_to_public_dict(sensor: SensorState) -> dict[str, float]:
        return {
            "engineRpm": round(sensor.engine_rpm, 2),
            "speedObd": round(sensor.speed_obd, 2),
            "throttlePosition": round(sensor.throttle_position, 2),
            "acceleratorPedalPositionD": round(sensor.accelerator_pedal_position_d, 2),
            "engineLoad": round(sensor.engine_load, 2),
            "engineCoolantTemperature": round(sensor.coolant_temp, 2),
            "intakeAirTemperature": round(sensor.intake_air_temp, 2),
            "fuelFlowRatePerHour": round(sensor.fuel_flow_rate, 2),
            "massAirFlowRate": round(sensor.mass_air_flow_rate, 2),
            "egrCommanded": round(sensor.egr_commanded, 2),
            "egrError": round(sensor.egr_error, 2),
            "exhaustPressureBank1": round(sensor.exhaust_pressure_bank1, 2),
            "dpfBank1DeltaPressure": round(sensor.dpf_bank1_delta_pressure, 2),
            "dpfBank1InletTemperature": round(sensor.dpf_bank1_inlet_temp, 2),
            "intakeManifoldPressure": round(sensor.intake_manifold_pressure, 2),
        }

    @staticmethod
    def _clamp(value: float, minimum: float, maximum: float) -> float:
        return max(minimum, min(maximum, value))

    @staticmethod
    def _assign_feature(features: dict[str, float | None], prefix: str, value: float) -> None:
        for key in features.keys():
            if key.startswith(prefix):
                features[key] = float(round(value, 4))
                return
