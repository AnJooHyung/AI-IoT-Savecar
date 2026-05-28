from simulator.app_types import ControlCommand
from simulator.dataset_loader import BaseSensorRow, DatasetLoader
from simulator.service import SimulatorService


EXHAUST_ALLOWED_AI_FEATURES = {
    "EngineCoolantTemperature(°C)",
    "EngineLoad(%)",
    "EngineRPM(RPM)",
    "Speed(OBD)(KM/h)",
    "IntakeAirTemperature(°C)",
    "TimingAdvance(°)",
    "TurboBoost&VacuumGauge(psi)",
    "FuelFlowRate/Hour(l/hr)",
}

COOLING_ALLOWED_AI_FEATURES = {
    "EngineCoolantTemperature(°C)",
    "EngineLoad(%)",
    "EngineRPM(RPM)",
    "Speed(OBD)(KM/h)",
    "IntakeAirTemperature(°C)",
    "Voltage(OBDAdapter)(V)",
}


def build_service() -> SimulatorService:
    return SimulatorService(
        loader=DatasetLoader(),
        latest_control=ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId="DPF_BLOCKAGE",
            symptoms=["EXHAUST_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="DPF 막힘",
            scenarioActive=True,
            throttle=45,
            brake=0,
        ),
        backend_sensor_data_url="http://localhost:8080/api/diagnosis/track-b/auto",
        backend_light_telemetry_url="http://localhost:8080/api/telemetry/light",
    )


class ZeroSpeedLoader:
    rows = []

    def next_row(self, throttle: int, gear: str, current_index: int) -> tuple[BaseSensorRow, int]:
        return BaseSensorRow(
            engine_rpm=920.0,
            speed_obd=0.0,
            engine_load=18.0,
            coolant_temp=82.0,
            intake_air_temp=28.0,
            fuel_flow_rate=1.8,
            throttle_position=float(throttle),
            intake_manifold_pressure=110.0,
            timing_advance=8.0,
            turbo_boost=1.4,
            voltage=13.8,
            feature_values={
                "EngineCoolantTemperature(°C)": 82.0,
                "EngineLoad(%)": 18.0,
                "EngineRPM(RPM)": 920.0,
                "Speed(OBD)(KM/h)": 0.0,
                "IntakeAirTemperature(°C)": 28.0,
                "TimingAdvance(°)": 8.0,
                "TurboBoost&VacuumGauge(psi)": 1.4,
                "FuelFlowRate/Hour(l/hr)": 1.8,
                "Voltage(OBDAdapter)(V)": 13.8,
            },
        ), current_index


def build_zero_speed_service(fault_scenario_id: str = "NORMAL", throttle: int = 25, brake: int = 0) -> SimulatorService:
    service = build_service()
    service.loader = ZeroSpeedLoader()
    service.snapshot_sender = lambda payload: 202
    service.light_telemetry_sender = lambda payload: 202
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId=fault_scenario_id,
            symptoms=[],
            triggerMode="AUTO_DETECT",
            autoDetectEnabled=True,
            scenarioId="NORMAL" if fault_scenario_id == "NORMAL" else "SMELL_BURNING",
            scenarioLabel=fault_scenario_id,
            scenarioActive=fault_scenario_id != "NORMAL",
            throttle=throttle,
            brake=brake,
        )
    )
    return service


def test_normal_control_still_buffers_samples_in_drive_gear():
    service = build_service()
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId="NORMAL",
            symptoms=[],
            triggerMode="AUTO_DETECT",
            autoDetectEnabled=True,
            scenarioId="NORMAL",
            scenarioLabel="정상 주행",
            scenarioActive=False,
            throttle=25,
            brake=0,
        )
    )

    service.sampling_tick()

    status = service.get_buffer_status()
    assert status.sampleCount == 1
    assert status.faultScenarioId == "NORMAL"


def test_drive_gear_corrects_zero_baseline_speed_in_window_payload():
    service = build_zero_speed_service(throttle=25, brake=0)

    for _ in range(10):
        service.sampling_tick()

    speeds = [sample["rawSignals"]["speedObd"] for sample in service.last_completed_driving_window["samples"]]
    assert min(speeds) > 0
    assert max(speeds) <= 30


def test_drive_gear_overheat_and_cooling_speeds_do_not_stick_at_zero():
    for scenario in ["EXHAUST_CATALYST_OVERHEAT", "COOLING_DEGRADATION"]:
        service = build_zero_speed_service(fault_scenario_id=scenario, throttle=35, brake=20)

        for _ in range(10):
            service.sampling_tick()

        speeds = [sample["rawSignals"]["speedObd"] for sample in service.last_completed_driving_window["samples"]]
        assert min(speeds) > 0


def test_drive_gear_allows_zero_speed_under_hard_braking():
    service = build_zero_speed_service(throttle=25, brake=95)

    sample = service.generate_sensor_sample(offset_sec=0)

    assert sample["sensors"]["speedObd"] == 0


def test_active_scenario_buffers_sample_with_exhaust_ecu():
    service = build_service()
    service.sampling_tick()

    assert len(service.sample_buffer) == 1
    sample = service.sample_buffer[0]
    assert sample["faultScenarioId"] == "DPF_BLOCKAGE"
    assert sample["gear"] == "D"
    assert sample["drivingState"] == "DRIVING"
    assert "exhaustPressureBank1" in sample["sensors"]


def test_p_gear_sample_has_zero_speed():
    service = build_service()
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="P",
            faultScenarioId="DPF_BLOCKAGE",
            symptoms=["EXHAUST_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="DPF 막힘",
            scenarioActive=True,
            throttle=0,
            brake=100,
        )
    )

    sample = service.generate_sensor_sample(offset_sec=0)

    assert sample["sensors"]["speedObd"] == 0
    assert sample["sensors"]["engineRpm"] == 850


def test_p_gear_does_not_buffer_or_send_samples():
    service = build_service()
    sent_payloads = []
    sent_track_a = []

    def fake_sender(payload: dict) -> int:
        sent_payloads.append(payload)
        return 202

    def fake_light_sender(payload: dict) -> int:
        sent_track_a.append(payload)
        return 202

    service.snapshot_sender = fake_sender
    service.light_telemetry_sender = fake_light_sender
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="P",
            faultScenarioId="DPF_BLOCKAGE",
            symptoms=["EXHAUST_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="DPF 막힘",
            scenarioActive=True,
            throttle=0,
            brake=100,
        )
    )

    for _ in range(12):
        service.sampling_tick()

    assert sent_payloads == []
    assert len(sent_track_a) == 12
    assert all(item["gear"] == "P" for item in sent_track_a)
    assert service.get_buffer_status().sampleCount == 0


def test_snapshot_payload_is_built_after_ten_samples():
    service = build_service()
    sent_payloads = []

    def fake_sender(payload: dict) -> int:
        sent_payloads.append(payload)
        return 200

    service.snapshot_sender = fake_sender

    for _ in range(10):
        service.sampling_tick()

    assert len(sent_payloads) == 1
    payload = sent_payloads[0]
    assert payload["vehicleId"] == "DIESEL-001"
    assert payload["windowId"]
    assert payload["windowStart"]
    assert payload["windowEnd"]
    assert payload["scenarioTag"] == "DPF_BLOCKAGE"
    assert payload["faultScenarioId"] == "DPF_BLOCKAGE"
    assert payload["sampleIntervalSec"] == 1
    assert len(payload["samples"]) == 10
    assert payload["samples"][0]["rawSignals"]["engineRpm"] > 0
    assert payload["samples"][0]["derivedSignals"]["dpfBank1DeltaPressure"] > 0
    assert payload["samples"][-1]["control"]["gear"] == "D"
    assert service.get_buffer_status().sampleCount == 0
    assert service.last_send_status == 200
    assert service.last_completed_driving_window is not None
    assert service.last_completed_driving_window["windowEnd"] == payload["windowEnd"]
    assert service.last_completed_driving_window_gear == "D"


def test_last_completed_window_is_retained_after_switching_to_park():
    service = build_service()

    for _ in range(10):
        service.sampling_tick()

    window_end = service.last_completed_driving_window["windowEnd"]

    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="P",
            faultScenarioId="DPF_BLOCKAGE",
            symptoms=["EXHAUST_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="DPF 막힘",
            scenarioActive=True,
            throttle=0,
            brake=100,
        )
    )
    service.sampling_tick()

    latest_window = service.get_latest_diagnosis_window()
    assert latest_window.available is True
    assert latest_window.window is not None
    assert latest_window.window.windowEnd == window_end
    assert latest_window.gearAtCapture == "D"


def test_light_telemetry_is_sent_every_tick():
    service = build_service()
    sent_track_a = []

    def fake_light_sender(payload: dict) -> int:
        sent_track_a.append(payload)
        return 202

    service.light_telemetry_sender = fake_light_sender

    service.sampling_tick()
    service.sampling_tick()

    assert len(sent_track_a) == 2
    assert sent_track_a[0]["vehicleId"] == "DIESEL-001"
    assert {"speedKmh", "rpm", "gear"} <= set(sent_track_a[0].keys())
    assert service.last_light_telemetry_status == 202


def test_scenario_change_clears_existing_buffer():
    service = build_service()
    service.sampling_tick()
    service.sampling_tick()
    assert len(service.sample_buffer) == 2

    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId="EXHAUST_CATALYST_OVERHEAT",
            symptoms=["BURNING_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            scenarioId="SMELL_BURNING",
            scenarioLabel="배기/촉매 과열",
            scenarioActive=True,
            throttle=30,
            brake=0,
        )
    )

    assert len(service.sample_buffer) == 0


def test_sender_failure_does_not_raise_and_sets_error_state():
    service = build_service()

    def failing_sender(_: dict) -> int:
        raise RuntimeError("backend unavailable")

    service.snapshot_sender = failing_sender

    for _ in range(10):
        service.sampling_tick()

    status = service.get_buffer_status()
    assert status.sampleCount == 0
    assert status.lastSendStatus is None
    assert "backend unavailable" in (status.lastSendError or "")


def test_scenarios_produce_distinct_representative_ecu_windows():
    def collect_window(fault_scenario_id: str, scenario_id: str, scenario_label: str, symptoms: list[str]) -> dict:
        service = build_service()
        service.snapshot_sender = lambda payload: 202
        service.light_telemetry_sender = lambda payload: 202
        service.apply_control(
            ControlCommand(
                vehicleId="DIESEL-001",
                gear="D",
                faultScenarioId=fault_scenario_id,
                symptoms=symptoms,
                triggerMode="AUTO_DETECT",
                autoDetectEnabled=True,
                scenarioId=scenario_id,
                scenarioLabel=scenario_label,
                scenarioActive=fault_scenario_id != "NORMAL",
                throttle=45,
                brake=0,
            )
        )
        for _ in range(10):
            service.sampling_tick()
        return service.last_completed_driving_window

    dpf = collect_window("DPF_BLOCKAGE", "SMELL_EXHAUST", "DPF 막힘", ["EXHAUST_SMELL"])
    exhaust = collect_window("EXHAUST_CATALYST_OVERHEAT", "SMELL_BURNING", "배기/촉매 과열", ["BURNING_SMELL"])
    cooling = collect_window("COOLING_DEGRADATION", "SMELL_FUEL", "냉각성능 저하", [])

    dpf_delta_mean = sum(sample["derivedSignals"]["dpfBank1DeltaPressure"] for sample in dpf["samples"]) / 10
    dpf_exhaust_mean = sum(sample["derivedSignals"]["exhaustPressureBank1"] for sample in dpf["samples"]) / 10
    exhaust_timing_mean = sum(sample["aiFeatures"]["TimingAdvance(°)"] for sample in exhaust["samples"]) / 10
    exhaust_turbo_mean = sum(sample["aiFeatures"]["TurboBoost&VacuumGauge(psi)"] for sample in exhaust["samples"]) / 10
    exhaust_fuel_mean = sum(sample["aiFeatures"]["FuelFlowRate/Hour(l/hr)"] for sample in exhaust["samples"]) / 10
    cooling_voltage_min = min(sample["aiFeatures"]["Voltage(OBDAdapter)(V)"] for sample in cooling["samples"])
    cooling_coolant_delta = (
        cooling["samples"][-1]["rawSignals"]["engineCoolantTemperature"]
        - cooling["samples"][0]["rawSignals"]["engineCoolantTemperature"]
    )

    assert dpf_delta_mean > 3.6
    assert dpf_exhaust_mean > 2.4
    assert exhaust_timing_mean > 1300
    assert exhaust_turbo_mean > 180
    assert exhaust_fuel_mean > 650
    assert cooling_coolant_delta > 3.0
    assert cooling_voltage_min < 1.0

    assert dpf_delta_mean > sum(sample["derivedSignals"]["dpfBank1DeltaPressure"] for sample in exhaust["samples"]) / 10
    assert dpf_exhaust_mean > sum(sample["derivedSignals"]["exhaustPressureBank1"] for sample in exhaust["samples"]) / 10


def test_exhaust_overheat_ai_features_only_change_allowed_sensors():
    normal = capture_window_payload("NORMAL")
    exhaust = capture_window_payload("EXHAUST_CATALYST_OVERHEAT")

    assert changed_ai_features(normal, exhaust) <= EXHAUST_ALLOWED_AI_FEATURES
    assert EXHAUST_ALLOWED_AI_FEATURES <= changed_ai_features(normal, exhaust)


def test_cooling_degradation_ai_features_only_change_allowed_sensors():
    normal = capture_window_payload("NORMAL")
    cooling = capture_window_payload("COOLING_DEGRADATION")

    assert changed_ai_features(normal, cooling) <= COOLING_ALLOWED_AI_FEATURES
    assert COOLING_ALLOWED_AI_FEATURES <= changed_ai_features(normal, cooling)


def capture_window_payload(fault_scenario_id: str) -> dict:
    service = build_service()
    service.snapshot_sender = lambda payload: 202
    service.light_telemetry_sender = lambda payload: 202
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId=fault_scenario_id,
            symptoms=[],
            triggerMode="AUTO_DETECT",
            autoDetectEnabled=True,
            scenarioId="NORMAL" if fault_scenario_id == "NORMAL" else "SMELL_BURNING",
            scenarioLabel=fault_scenario_id,
            scenarioActive=fault_scenario_id != "NORMAL",
            throttle=45,
            brake=0,
        )
    )
    for _ in range(10):
        service.sampling_tick()
    return service.last_completed_driving_window


def changed_ai_features(baseline: dict, scenario: dict) -> set[str]:
    changed = set()
    for baseline_sample, scenario_sample in zip(baseline["samples"], scenario["samples"], strict=True):
        baseline_features = baseline_sample["aiFeatures"]
        scenario_features = scenario_sample["aiFeatures"]
        for key, value in scenario_features.items():
            if value != baseline_features.get(key):
                changed.add(key)
    return changed
