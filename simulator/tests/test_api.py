from fastapi.testclient import TestClient

from simulator.app import app, service
from simulator.app_types import ControlCommand


client = TestClient(app)


def test_health_endpoint():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_default_backend_target_points_to_local_backend():
    assert service.backend_sensor_data_url == "http://127.0.0.1:8080/api/diagnosis/track-b/auto"
    assert service.backend_light_telemetry_url == "http://127.0.0.1:8080/api/telemetry/light"


def test_default_control_latest_state():
    response = client.get("/control/latest")

    assert response.status_code == 200
    assert response.json() == {
        "vehicleId": "DIESEL-001",
        "gear": "D",
        "faultScenarioId": "DPF_BLOCKAGE",
        "symptoms": ["EXHAUST_SMELL"],
        "triggerMode": "MANUAL_REQUEST",
        "autoDetectEnabled": False,
        "scenarioId": "SMELL_EXHAUST",
        "scenarioLabel": "DPF 막힘",
        "scenarioActive": True,
        "throttle": 45,
        "brake": 0,
    }


def test_control_updates_latest_state_and_driving_state():
    payload = {
        "vehicleId": "DIESEL-001",
        "gear": "P",
        "faultScenarioId": "NORMAL",
        "symptoms": [],
        "triggerMode": "AUTO_DETECT",
        "autoDetectEnabled": True,
        "throttle": 20,
        "brake": 5,
    }

    response = client.post("/control", json=payload)

    assert response.status_code == 200
    body = response.json()
    assert body["accepted"] is True
    assert body["vehicleId"] == "DIESEL-001"
    assert "appliedAt" in body

    latest = client.get("/control/latest")
    assert latest.status_code == 200
    assert latest.json() == {
        **payload,
        "scenarioId": "NORMAL",
        "scenarioLabel": "정상 주행",
        "scenarioActive": False,
    }

    driving = client.get("/simulator/driving-state")
    assert driving.status_code == 200
    assert driving.json()["vehicleId"] == "DIESEL-001"
    assert driving.json()["gear"] == "P"
    assert driving.json()["speed"] == 0
    assert driving.json()["rpm"] == 850


def test_cors_preflight_for_control():
    response = client.options(
        "/control",
        headers={
            "Origin": "http://localhost:3000",
            "Access-Control-Request-Method": "POST",
        },
    )

    assert response.status_code == 200
    assert response.headers["access-control-allow-origin"] == "http://localhost:3000"
    assert "POST" in response.headers["access-control-allow-methods"]


def test_latest_diagnosis_window_endpoint_returns_window_after_ten_samples():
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

    for _ in range(10):
        service.sampling_tick()

    response = client.get("/simulator/diagnosis-window/latest")

    assert response.status_code == 200
    body = response.json()
    assert body["available"] is True
    assert body["window"]["vehicleId"] == "DIESEL-001"
    assert body["window"]["windowId"]
    assert body["window"]["scenarioTag"] == "DPF_BLOCKAGE"
    assert body["window"]["faultScenarioId"] == "DPF_BLOCKAGE"
    assert len(body["window"]["samples"]) == 10
    assert body["gearAtCapture"] == "D"
