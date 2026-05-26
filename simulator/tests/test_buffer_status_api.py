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
            faultScenarioId="DPF_BLOCKAGE",
            symptoms=["EXHAUST_SMELL"],
            triggerMode="MANUAL_REQUEST",
            autoDetectEnabled=False,
            scenarioId="SMELL_EXHAUST",
            scenarioLabel="DPF 막힘",
            scenarioActive=True,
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
    assert body["scenarioId"] == "SMELL_EXHAUST"
    assert body["faultScenarioId"] == "DPF_BLOCKAGE"
    assert body["sampleCount"] >= 1
    assert body["snapshotWindowSec"] == 10
    assert body["sampleIntervalSec"] == 1
