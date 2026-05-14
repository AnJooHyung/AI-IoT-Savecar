from simulator.app_types import ControlCommand
from simulator.dataset_loader import DatasetLoader
from simulator.service import SimulatorService


def build_service() -> SimulatorService:
    return SimulatorService(
        loader=DatasetLoader(),
        latest_control=ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="매캐한 배기가스 냄새",
            scenarioActive=True,
            throttle=45,
            brake=0,
        ),
        backend_sensor_data_url="http://localhost:8080/sensor/data",
    )


def test_inactive_or_normal_control_does_not_buffer_samples():
    service = build_service()
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            scenarioId="NORMAL",
            scenarioLabel="정상 주행",
            scenarioActive=False,
            throttle=25,
            brake=0,
        )
    )

    service.sampling_tick()

    assert service.get_buffer_status().sampleCount == 0


def test_active_scenario_buffers_sample_with_exhaust_ecu():
    service = build_service()

    service.sampling_tick()

    assert len(service.sample_buffer) == 1
    sample = service.sample_buffer[0]
    assert sample["offsetSec"] == 0
    assert "exhaustEcu" in sample["ecuGroups"]
    assert sample["driving"]["gear"] == "D"


def test_p_gear_sample_has_zero_speed():
    service = build_service()
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="P",
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="매캐한 배기가스 냄새",
            scenarioActive=True,
            throttle=0,
            brake=100,
        )
    )

    sample = service.generate_sensor_sample(offset_sec=0)

    assert sample["driving"]["speed"] == 0
    assert sample["driving"]["rpm"] == 850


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
    assert payload["scenarioId"] == "SMELL_EXHAUST"
    assert payload["snapshotWindowSec"] == 10
    assert payload["sampleIntervalSec"] == 1
    assert len(payload["samples"]) == 10
    assert payload["samples"][0]["offsetSec"] == 0
    assert payload["samples"][-1]["offsetSec"] == 9
    assert service.get_buffer_status().sampleCount == 0
    assert service.last_send_status == 200


def test_scenario_change_clears_existing_buffer():
    service = build_service()
    service.sampling_tick()
    service.sampling_tick()
    assert len(service.sample_buffer) == 2

    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            scenarioId="SMELL_FUEL",
            scenarioLabel="연료 냄새",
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
