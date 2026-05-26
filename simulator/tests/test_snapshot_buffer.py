from simulator.app_types import ControlCommand
from simulator.dataset_loader import DatasetLoader
from simulator.service import SimulatorService


def build_service() -> SimulatorService:
    return SimulatorService(
        loader=DatasetLoader(),
        latest_control=ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId="DIESEL_SMOKE_AIR_INTAKE",
            symptoms=["EXHAUST_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="매연 증가/흡기 이상 의심",
            scenarioActive=True,
            throttle=45,
            brake=0,
        ),
        backend_sensor_data_url="http://localhost:8080/api/diagnosis/track-b/auto",
        backend_light_telemetry_url="http://localhost:8080/api/telemetry/light",
    )


def build_sample_for(service: SimulatorService, fault_scenario_id: str) -> dict:
    service.current_index = 0
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId=fault_scenario_id,
            symptoms=["EXHAUST_SMELL"],
            triggerMode="AUTO_DETECT",
            autoDetectEnabled=True,
            scenarioLabel="test",
            scenarioActive=fault_scenario_id != "NORMAL",
            throttle=45,
            brake=0,
        )
    )
    return service.generate_sensor_sample(offset_sec=0)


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
            throttle=25,
            brake=0,
        )
    )

    service.sampling_tick()

    status = service.get_buffer_status()
    assert status.sampleCount == 1
    assert status.faultScenarioId == "NORMAL"


def test_active_scenario_buffers_sample_with_new_sensor_fields():
    service = build_service()

    service.sampling_tick()

    assert len(service.sample_buffer) == 1
    sample = service.sample_buffer[0]
    assert sample["faultScenarioId"] == "DIESEL_SMOKE_AIR_INTAKE"
    assert sample["gear"] == "D"
    assert sample["drivingState"] == "DRIVING"
    assert "voltageObdAdapter" in sample["sensors"]
    assert "fuelFlowRatePerMinute" in sample["sensors"]
    assert "accelerationSensorTotal" in sample["sensors"]


def test_p_gear_sample_has_zero_speed_and_idle_rpm():
    service = build_service()
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="P",
            faultScenarioId="COOLANT_LEAK_OVERHEAT",
            symptoms=["BURNING_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            throttle=0,
            brake=100,
        )
    )

    sample = service.generate_sensor_sample(offset_sec=0)

    assert sample["sensors"]["speedObd"] == 0
    assert sample["sensors"]["engineRpm"] == 850


def test_p_gear_does_not_buffer_or_send_track_b_samples():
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
            faultScenarioId="BURNING_RUBBER_BELT",
            symptoms=["BURNING_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            throttle=0,
            brake=100,
        )
    )

    for _ in range(12):
        service.sampling_tick()

    assert sent_payloads == []
    assert len(sent_track_a) == 12
    assert all(item["gear"] == "P" for item in sent_track_a)
    assert service.get_buffer_status().active is False
    assert service.get_buffer_status().sampleCount == 0


def test_track_b_snapshot_is_created_after_ten_drive_samples_and_sent_as_legacy_payload():
    service = build_service()
    sent_payloads = []

    def fake_sender(payload: dict) -> int:
        sent_payloads.append(payload)
        return 202

    service.snapshot_sender = fake_sender

    for _ in range(10):
        service.sampling_tick()

    assert len(sent_payloads) == 1
    payload = sent_payloads[0]
    assert payload["vehicleId"] == "DIESEL-001"
    assert payload["windowStart"]
    assert payload["windowEnd"]
    assert payload["scenarioTag"] == "DIESEL_SMOKE_AIR_INTAKE"
    assert payload["symptoms"] == ["EXHAUST_SMELL"]
    assert payload["ecuSignals"]["engineCoolantTemperature"] > 0
    assert payload["ecuSignals"]["fuelFlowRatePerHour"] >= 0
    assert payload["nodeSignals"]["speedObd"] >= 0
    assert payload["nodeSignals"]["engineRpm"] > 0
    assert "samples" not in payload
    assert service.last_track_b_snapshot is not None
    assert len(service.last_track_b_snapshot["samples"]) == 10
    assert service.last_track_b_snapshot["samples"][0]["sensors"]["voltageObdAdapter"] > 0
    assert service.get_buffer_status().sampleCount == 0
    assert service.last_send_status == 202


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
            faultScenarioId="BELT_SLIP_VOLTAGE_UNSTABLE",
            symptoms=["VIBRATION"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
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


def test_symptoms_do_not_change_sensor_pattern_for_same_fault_scenario():
    service = build_service()

    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId="BELT_SLIP_VOLTAGE_UNSTABLE",
            symptoms=["EXHAUST_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            throttle=45,
            brake=0,
        )
    )
    first_sample = service.generate_sensor_sample(offset_sec=0)

    service.current_index = 0
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId="BELT_SLIP_VOLTAGE_UNSTABLE",
            symptoms=["NOISE"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            throttle=45,
            brake=0,
        )
    )
    second_sample = service.generate_sensor_sample(offset_sec=0)

    assert first_sample["sensors"] == second_sample["sensors"]


def test_new_fault_scenarios_change_expected_sensor_groups():
    service = build_service()

    normal_sample = build_sample_for(service, "NORMAL")
    coolant_sample = build_sample_for(service, "COOLANT_LEAK_OVERHEAT")
    belt_sample = build_sample_for(service, "BELT_SLIP_VOLTAGE_UNSTABLE")
    rich_sample = build_sample_for(service, "FUEL_SYSTEM_RICH")
    exhaust_sample = build_sample_for(service, "EXHAUST_INCOMPLETE_COMBUSTION")
    smoke_sample = build_sample_for(service, "DIESEL_SMOKE_AIR_INTAKE")
    rubber_sample = build_sample_for(service, "BURNING_RUBBER_BELT")

    assert coolant_sample["sensors"]["engineCoolantTemperature"] > normal_sample["sensors"]["engineCoolantTemperature"]
    assert belt_sample["sensors"]["voltageObdAdapter"] < normal_sample["sensors"]["voltageObdAdapter"]
    assert rich_sample["sensors"]["fuelFlowRatePerHour"] > normal_sample["sensors"]["fuelFlowRatePerHour"]
    assert exhaust_sample["sensors"]["engineKwAtTheWheels"] < normal_sample["sensors"]["engineKwAtTheWheels"]
    assert smoke_sample["sensors"]["engineLoad"] > normal_sample["sensors"]["engineLoad"]
    assert rubber_sample["sensors"]["accelerationSensorTotal"] > normal_sample["sensors"]["accelerationSensorTotal"]
