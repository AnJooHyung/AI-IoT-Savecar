from fastapi.testclient import TestClient

from simulator.app import app, service
from simulator.app_types import ControlCommand


client = TestClient(app)


def test_buffer_status_endpoint_returns_current_state():
    service.sample_buffer.clear()
    service.last_snapshot_sent_at = None
    service.last_send_status = None
    service.last_send_error = None
    service.apply_control(
        ControlCommand(
            vehicleId="DIESEL-001",
            gear="D",
            faultScenarioId="BELT_SLIP_VOLTAGE_UNSTABLE",
            symptoms=["VIBRATION"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            throttle=45,
            brake=0,
        )
    )

    service.sampling_tick()
    response = client.get("/simulator/buffer-status")

    assert response.status_code == 200
    body = response.json()
    assert body["active"] is True
    assert body["vehicleId"] == "DIESEL-001"
    assert body["scenarioId"] == "SMELL_BURNING"
    assert body["faultScenarioId"] == "BELT_SLIP_VOLTAGE_UNSTABLE"
    assert body["sampleCount"] >= 1
    assert body["snapshotWindowSec"] == 10
    assert body["sampleIntervalSec"] == 1
