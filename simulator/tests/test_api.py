from fastapi.testclient import TestClient

from simulator.app import app


client = TestClient(app)


def test_health_endpoint():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_default_control_latest_state():
    response = client.get("/control/latest")

    assert response.status_code == 200
    assert response.json() == {
        "vehicleId": "DIESEL-001",
        "gear": "D",
        "faultScenarioId": "NORMAL",
        "symptoms": [],
        "triggerMode": "MANUAL_REQUEST",
        "autoDetectEnabled": False,
        "scenarioId": "NORMAL",
        "scenarioLabel": "정상 주행",
        "scenarioActive": False,
        "throttle": 25,
        "brake": 0,
    }


def test_control_updates_latest_state_and_driving_state():
    payload = {
        "vehicleId": "DIESEL-001",
        "gear": "P",
        "faultScenarioId": "COOLANT_LEAK_OVERHEAT",
        "symptoms": ["BURNING_SMELL"],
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
        "scenarioId": "SMELL_BURNING",
        "scenarioLabel": "냉각수 누수/엔진 과열 의심",
        "scenarioActive": True,
    }

    driving = client.get("/simulator/driving-state")
    assert driving.status_code == 200
    assert driving.json()["vehicleId"] == "DIESEL-001"
    assert driving.json()["gear"] == "P"
    assert driving.json()["speed"] == 0
    assert driving.json()["rpm"] == 850


def test_legacy_fault_scenario_is_normalized_to_new_fault_id():
    response = client.post(
        "/control",
        json={
            "vehicleId": "DIESEL-001",
            "gear": "D",
            "faultScenarioId": "COOLING_DEGRADATION",
            "symptoms": [],
            "triggerMode": "MANUAL_REQUEST",
            "autoDetectEnabled": False,
            "throttle": 30,
            "brake": 0,
        },
    )

    assert response.status_code == 200

    latest = client.get("/control/latest")
    assert latest.status_code == 200
    assert latest.json()["faultScenarioId"] == "COOLANT_LEAK_OVERHEAT"
    assert latest.json()["scenarioLabel"] == "냉각수 누수/엔진 과열 의심"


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
