from __future__ import annotations

from datetime import datetime, timezone
from typing import Literal

from pydantic import BaseModel, Field, model_validator


Gear = Literal["P", "R", "N", "D"]
ScenarioId = Literal["NORMAL", "SMELL_EXHAUST", "SMELL_BURNING", "SMELL_FUEL"]
FaultScenarioId = Literal[
    "NORMAL",
    "DPF_BLOCKAGE",
    "EXHAUST_CATALYST_OVERHEAT",
    "COOLING_DEGRADATION",
]
TriggerMode = Literal["AUTO_DETECT", "MANUAL_REQUEST"]


FAULT_TO_LEGACY_SCENARIO: dict[FaultScenarioId, ScenarioId] = {
    "NORMAL": "NORMAL",
    "DPF_BLOCKAGE": "SMELL_EXHAUST",
    "EXHAUST_CATALYST_OVERHEAT": "SMELL_BURNING",
    "COOLING_DEGRADATION": "SMELL_BURNING",
}

FAULT_TO_LABEL: dict[FaultScenarioId, str] = {
    "NORMAL": "정상 주행",
    "DPF_BLOCKAGE": "DPF 막힘",
    "EXHAUST_CATALYST_OVERHEAT": "배기/촉매 과열",
    "COOLING_DEGRADATION": "냉각성능 저하",
}

LEGACY_TO_FAULT_SCENARIO: dict[ScenarioId, FaultScenarioId] = {
    "NORMAL": "NORMAL",
    "SMELL_EXHAUST": "DPF_BLOCKAGE",
    "SMELL_BURNING": "EXHAUST_CATALYST_OVERHEAT",
    "SMELL_FUEL": "COOLING_DEGRADATION",
}


class ControlCommand(BaseModel):
    vehicleId: str = Field(min_length=1)
    gear: Gear
    faultScenarioId: FaultScenarioId | None = None
    symptoms: list[str] = Field(default_factory=list)
    triggerMode: TriggerMode = "MANUAL_REQUEST"
    autoDetectEnabled: bool = False
    scenarioId: ScenarioId | None = None
    scenarioLabel: str | None = None
    scenarioActive: bool | None = None
    throttle: int = Field(ge=0, le=100)
    brake: int = Field(ge=0, le=100)

    @model_validator(mode="after")
    def populate_compatibility_fields(self) -> "ControlCommand":
        fault_scenario_id = self.faultScenarioId
        if fault_scenario_id is None:
            if self.scenarioId is None:
                raise ValueError("faultScenarioId or scenarioId is required")
            fault_scenario_id = LEGACY_TO_FAULT_SCENARIO[self.scenarioId]
            self.faultScenarioId = fault_scenario_id

        if self.scenarioId is None:
            self.scenarioId = FAULT_TO_LEGACY_SCENARIO[fault_scenario_id]
        if self.scenarioLabel is None:
            self.scenarioLabel = FAULT_TO_LABEL[fault_scenario_id]
        if self.scenarioActive is None:
            self.scenarioActive = fault_scenario_id != "NORMAL"

        return self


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
    faultScenarioId: FaultScenarioId
    scenarioActive: bool
    sampleCount: int
    snapshotWindowSec: int
    sampleIntervalSec: int
    backendUrl: str
    lastSnapshotSentAt: str | None
    lastSendStatus: int | None
    lastSendError: str | None


class RawSignalsPayload(BaseModel):
    engineRpm: float
    speedObd: float
    engineLoad: float
    engineCoolantTemperature: float
    intakeAirTemperature: float
    fuelFlowRatePerHour: float
    throttlePosition: float
    intakeManifoldPressure: float


class DerivedSignalsPayload(BaseModel):
    egrCommanded: float
    egrError: float
    exhaustPressureBank1: float
    dpfBank1DeltaPressure: float
    dpfBank1InletTemperature: float
    massAirFlowRate: float
    acceleratorPedalPositionD: float


class ControlSnapshotPayload(BaseModel):
    gear: Gear
    throttle: float
    brake: float


class EcuWindowSamplePayload(BaseModel):
    timestamp: str
    rawSignals: RawSignalsPayload
    derivedSignals: DerivedSignalsPayload
    aiFeatures: dict[str, float | None] = Field(default_factory=dict)
    control: ControlSnapshotPayload


class EcuWindowPayload(BaseModel):
    vehicleId: str
    windowId: str
    windowStart: str
    windowEnd: str
    sampleIntervalSec: int
    scenarioTag: str
    faultScenarioId: FaultScenarioId
    symptoms: list[str] = Field(default_factory=list)
    samples: list[EcuWindowSamplePayload]


class DiagnosisWindowResponse(BaseModel):
    available: bool
    window: EcuWindowPayload | None
    capturedAt: str | None
    gearAtCapture: Literal["R", "N", "D"] | None
