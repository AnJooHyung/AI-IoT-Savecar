from __future__ import annotations

from datetime import datetime, timezone
from typing import Literal

from pydantic import BaseModel, Field


Gear = Literal["P", "R", "N", "D"]
ScenarioId = Literal["NORMAL", "SMELL_EXHAUST", "SMELL_BURNING", "SMELL_FUEL"]


class ControlCommand(BaseModel):
    vehicleId: str = Field(min_length=1)
    gear: Gear
    scenarioId: ScenarioId
    scenarioLabel: str = Field(min_length=1)
    scenarioActive: bool
    throttle: int = Field(ge=0, le=100)
    brake: int = Field(ge=0, le=100)


class ControlAcceptedResponse(BaseModel):
    accepted: bool
    vehicleId: str
    appliedAt: str

    @classmethod
    def build_success(cls, vehicle_id: str) -> "ControlAcceptedResponse":
        return cls(
            accepted=True,
            vehicleId=vehicle_id,
            appliedAt=datetime.now(timezone.utc).isoformat(),
        )


class HealthResponse(BaseModel):
    status: str


class DrivingStateResponse(BaseModel):
    vehicleId: str
    km: float
    speed: int
    rpm: int
    gear: Gear


class BufferStatusResponse(BaseModel):
    active: bool
    vehicleId: str
    scenarioId: ScenarioId
    scenarioActive: bool
    sampleCount: int
    snapshotWindowSec: int
    sampleIntervalSec: int
    backendUrl: str
    lastSnapshotSentAt: str | None
    lastSendStatus: int | None
    lastSendError: str | None
