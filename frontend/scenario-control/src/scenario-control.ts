export type FaultScenarioId = 'NORMAL' | 'EXHAUST_CATALYST_OVERHEAT' | 'COOLING_DEGRADATION'

export type Gear = 'P' | 'R' | 'N' | 'D'

export type FaultScenarioDefinition = {
  id: FaultScenarioId
  label: string
  description: string
  chip: string
  accent: 'green' | 'orange'
}

export type ControlFormState = {
  gear: Gear
  faultScenarioId: FaultScenarioId
  accelerator: number
  brake: number
}

export type ControlPayload = {
  faultScenarioId: FaultScenarioId
  gear: Gear
  accelerator: number
  brake: number
}

export type DriverInputDefaults = {
  accelerator: number
  brake: number
}

export const faultScenarioDefinitions: FaultScenarioDefinition[] = [
  {
    id: 'NORMAL',
    label: '정상 주행',
    description: '기본 상태',
    chip: 'NORMAL',
    accent: 'green',
  },
  {
    id: 'EXHAUST_CATALYST_OVERHEAT',
    label: '배기/촉매 과열',
    description: '배기 온도 증가',
    chip: 'EXHAUST_OVERHEAT',
    accent: 'orange',
  },
  {
    id: 'COOLING_DEGRADATION',
    label: '냉각성능 저하',
    description: '냉각 효율 저하',
    chip: 'COOLING_DEGRADATION',
    accent: 'orange',
  },
]

export const defaultControlState: ControlFormState = {
  gear: 'D',
  faultScenarioId: 'EXHAUST_CATALYST_OVERHEAT',
  accelerator: 45,
  brake: 0,
}

const scenarioDriverDefaults: Record<FaultScenarioId, DriverInputDefaults> = {
  NORMAL: { accelerator: 25, brake: 0 },
  EXHAUST_CATALYST_OVERHEAT: { accelerator: 45, brake: 0 },
  COOLING_DEGRADATION: { accelerator: 35, brake: 20 },
}

const gearDriverOverrides: Partial<Record<Gear, DriverInputDefaults>> = {
  P: { accelerator: 0, brake: 100 },
  N: { accelerator: 10, brake: 0 },
  R: { accelerator: 10, brake: 0 },
}

export function getDriverInputDefaults(
  faultScenarioId: FaultScenarioId,
  gear: Gear,
): DriverInputDefaults {
  if (gear === 'D') {
    return scenarioDriverDefaults[faultScenarioId]
  }

  return gearDriverOverrides[gear] ?? scenarioDriverDefaults[faultScenarioId]
}

export function applyFaultScenarioSelection(
  currentState: ControlFormState,
  faultScenarioId: FaultScenarioId,
): ControlFormState {
  const defaults = getDriverInputDefaults(faultScenarioId, currentState.gear)
  return {
    ...currentState,
    faultScenarioId,
    accelerator: defaults.accelerator,
    brake: defaults.brake,
  }
}

export function applyGearSelection(currentState: ControlFormState, gear: Gear): ControlFormState {
  const defaults = getDriverInputDefaults(currentState.faultScenarioId, gear)
  return {
    ...currentState,
    gear,
    accelerator: defaults.accelerator,
    brake: defaults.brake,
  }
}

export function buildControlPayload(state: ControlFormState): ControlPayload {
  return {
    faultScenarioId: state.faultScenarioId,
    gear: state.gear,
    accelerator: state.accelerator,
    brake: state.brake,
  }
}
