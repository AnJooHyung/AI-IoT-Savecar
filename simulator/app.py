from __future__ import annotations

import asyncio
from contextlib import asynccontextmanager, suppress
import logging
import os

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from simulator.app_types import (
    BufferStatusResponse,
    ControlAcceptedResponse,
    ControlCommand,
    DiagnosisWindowResponse,
    DrivingStateResponse,
    HealthResponse,
)
from simulator.dataset_loader import DatasetLoader
from simulator.service import SimulatorService


logging.basicConfig(level=logging.INFO, format="%(message)s")

# simulator는 현재 10초 averaged Track B payload producer 역할을 한다.
# dashboard 직접 계약은 backend가 책임지므로, 여기서는 backend 자동 진단 endpoint로만 전송한다.
BACKEND_SENSOR_DATA_URL = os.getenv(
    "BACKEND_SENSOR_DATA_URL",
    "http://100.86.18.56:8080/api/diagnosis/track-b/auto",
)
BACKEND_LIGHT_TELEMETRY_URL = os.getenv(
    "BACKEND_LIGHT_TELEMETRY_URL",
    "http://100.86.18.56:8080/api/telemetry/light",
)

DEFAULT_CONTROL = ControlCommand(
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

service = SimulatorService(
    loader=DatasetLoader(),
    latest_control=DEFAULT_CONTROL,
    backend_sensor_data_url=BACKEND_SENSOR_DATA_URL,
    backend_light_telemetry_url=BACKEND_LIGHT_TELEMETRY_URL,
)


async def _sampling_loop() -> None:
    logging.getLogger(__name__).info(
        "[SIMULATOR] sampling loop started interval=%ss window=%ss",
        service.sample_interval_sec,
        service.snapshot_window_sec,
    )
    while True:
        await asyncio.to_thread(service.sampling_tick)
        await asyncio.sleep(service.sample_interval_sec)


@asynccontextmanager
async def lifespan(_: FastAPI):
    if os.getenv("PYTEST_CURRENT_TEST"):
        yield
        return

    task = asyncio.create_task(_sampling_loop())
    try:
        yield
    finally:
        task.cancel()
        with suppress(asyncio.CancelledError):
            await task


app = FastAPI(title="Scenario Simulator", version="0.1.0", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        "http://localhost:3000",
        "http://127.0.0.1:3000",
        "http://100.86.18.56:3000",
        "http://localhost:5173",
        "http://127.0.0.1:5173",
        "http://100.86.18.56:5173",
        "http://localhost:5174",
        "http://127.0.0.1:5174",
        "http://100.86.18.56:5174",
    ],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health", response_model=HealthResponse)
def get_health() -> HealthResponse:
    return HealthResponse(status="ok")


@app.post("/control", response_model=ControlAcceptedResponse)
def post_control(payload: ControlCommand) -> ControlAcceptedResponse:
    return service.apply_control(payload)


@app.get("/control/latest", response_model=ControlCommand)
def get_latest_control() -> ControlCommand:
    return service.latest_control


@app.get("/simulator/driving-state", response_model=DrivingStateResponse)
def get_driving_state() -> DrivingStateResponse:
    return service.get_driving_state()


@app.get("/simulator/buffer-status", response_model=BufferStatusResponse)
def get_buffer_status() -> BufferStatusResponse:
    return service.get_buffer_status()


@app.get("/simulator/diagnosis-window/latest", response_model=DiagnosisWindowResponse)
def get_latest_diagnosis_window() -> DiagnosisWindowResponse:
    return service.get_latest_diagnosis_window()
