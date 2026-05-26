from __future__ import annotations

from datetime import datetime, timezone
from typing import Literal

from pydantic import BaseModel, Field, model_validator


Gear = Literal["P", "R", "N", "D"]
ScenarioId = Literal["NORMAL", "SMELL_EXHAUST", "SMELL_BURNING", "SMELL_FUEL"]
FaultScenarioId = Literal[
    "NORMAL",
    "COOLANT_LEAK_OVERHEAT",
    "BELT_SLIP_VOLTAGE_UNSTABLE",
    "FUEL_SYSTEM_RICH",
    "EXHAUST_INCOMPLETE_COMBUSTION",
    "DIESEL_SMOKE_AIR_INTAKE",
    "BURNING_RUBBER_BELT",
]
FaultScenarioInput = Literal[
    "NORMAL",
    "COOLANT_LEAK_OVERHEAT",
    "BELT_SLIP_VOLTAGE_UNSTABLE",
    "FUEL_SYSTEM_RICH",
    "EXHAUST_INCOMPLETE_COMBUSTION",
    "DIESEL_SMOKE_AIR_INTAKE",
    "BURNING_RUBBER_BELT",
    "DPF_BLOCKAGE",
    "EXHAUST_CATALYST_OVERHEAT",
    "COOLING_DEGRADATION",
]
TriggerMode = Literal["AUTO_DETECT", "MANUAL_REQUEST"]


LEGACY_FAULT_TO_CANONICAL: dict[str, FaultScenarioId] = {
    "DPF_BLOCKAGE": "DIESEL_SMOKE_AIR_INTAKE",
    "EXHAUST_CATALYST_OVERHEAT": "EXHAUST_INCOMPLETE_COMBUSTION",
    "COOLING_DEGRADATION": "COOLANT_LEAK_OVERHEAT",
}

FAULT_TO_LEGACY_SCENARIO: dict[FaultScenarioId, ScenarioId] = {
    "NORMAL": "NORMAL",
    "COOLANT_LEAK_OVERHEAT": "SMELL_BURNING",
    "BELT_SLIP_VOLTAGE_UNSTABLE": "SMELL_BURNING",
    "FUEL_SYSTEM_RICH": "SMELL_FUEL",
    "EXHAUST_INCOMPLETE_COMBUSTION": "SMELL_EXHAUST",
    "DIESEL_SMOKE_AIR_INTAKE": "SMELL_EXHAUST",
    "BURNING_RUBBER_BELT": "SMELL_BURNING",
}

FAULT_TO_LABEL: dict[FaultScenarioId, str] = {
    "NORMAL": "정상 주행",
    "COOLANT_LEAK_OVERHEAT": "냉각수 누수/엔진 과열 의심",
    "BELT_SLIP_VOLTAGE_UNSTABLE": "벨트 슬립/전압 불안정 의심",
    "FUEL_SYSTEM_RICH": "연료 과분사/연소 이상 의심",
    "EXHAUST_INCOMPLETE_COMBUSTION": "배기 냄새/불완전연소 의심",
    "DIESEL_SMOKE_AIR_INTAKE": "매연 증가/흡기 이상 의심",
    "BURNING_RUBBER_BELT": "고무 타는 냄새/벨트 마찰 의심",
}

LEGACY_TO_FAULT_SCENARIO: dict[ScenarioId, FaultScenarioId] = {
    "NORMAL": "NORMAL",
    "SMELL_EXHAUST": "EXHAUST_INCOMPLETE_COMBUSTION",
    "SMELL_BURNING": "BURNING_RUBBER_BELT",
    "SMELL_FUEL": "FUEL_SYSTEM_RICH",
}


def normalize_fault_scenario_id(value: str) -> FaultScenarioId:
    if value in LEGACY_FAULT_TO_CANONICAL:
        return LEGACY_FAULT_TO_CANONICAL[value]
    return value  # type: ignore[return-value]


class ControlCommand(BaseModel):
    vehicleId: str = Field(min_length=1)
    gear: Gear
    faultScenarioId: FaultScenarioInput | None = None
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
        if self.faultScenarioId is None:
            if self.scenarioId is None:
                raise ValueError("faultScenarioId or scenarioId is required")
            fault_scenario_id = LEGACY_TO_FAULT_SCENARIO[self.scenarioId]
        else:
            fault_scenario_id = normalize_fault_scenario_id(self.faultScenarioId)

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
