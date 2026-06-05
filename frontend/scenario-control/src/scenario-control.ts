export type FaultScenarioId =
  | 'NORMAL'
  | 'EXHAUST_CATALYST_OVERHEAT'
  | 'COOLING_DEGRADATION'

export type Gear = 'P' | 'R' | 'N' | 'D'

export type FaultScenarioDefinition = {
  id: FaultScenarioId
  label: string
  description: string
  chip: string
  accent: 'green' | 'orange'
  symptoms: string[]
}

export type ControlFormState = {
  vehicleId: string
  gear: Gear
  faultScenarioId: FaultScenarioId
  throttle: number
  brake: number
}

export type ControlPayload = {
  vehicleId: string
  gear: Gear
  faultScenarioId: FaultScenarioId
  triggerMode: 'MANUAL_REQUEST'
  autoDetectEnabled: false
  throttle: number
  brake: number
  symptoms: string[]
}

export type DriverInputDefaults = {
  throttle: number
  brake: number
}

export const faultScenarioDefinitions: FaultScenarioDefinition[] = [
  {
    id: 'NORMAL',
    label: '정상 주행',
    description: '기본 상태',
    chip: 'NORMAL',
    accent: 'green',
    symptoms: [],
  },
  {
    id: 'EXHAUST_CATALYST_OVERHEAT',
    label: '배기/촉매 과열',
    description: '배기 온도 상승',
    chip: 'EXHAUST_OVERHEAT',
    accent: 'orange',
    symptoms: ['BURNING_SMELL', 'EXCESS_HEAT'],
  },
  {
    id: 'COOLING_DEGRADATION',
    label: '냉각 성능 저하',
    description: '냉각 효율 저하',
    chip: 'COOLING_DEGRADATION',
    accent: 'orange',
    symptoms: ['COOLANT_WARNING', 'HEAT_BUILDUP'],
  },
]

export const defaultControlState: ControlFormState = {
  vehicleId: 'DIESEL-001',
  gear: 'D',
  faultScenarioId: 'NORMAL',
  throttle: 25,
  brake: 0,
}

const scenarioDriverDefaults: Record<FaultScenarioId, DriverInputDefaults> = {
  NORMAL: { throttle: 25, brake: 0 },
  EXHAUST_CATALYST_OVERHEAT: { throttle: 45, brake: 0 },
  COOLING_DEGRADATION: { throttle: 35, brake: 20 },
}

const gearDriverOverrides: Partial<Record<Gear, DriverInputDefaults>> = {
  P: { throttle: 0, brake: 100 },
  N: { throttle: 10, brake: 0 },
  R: { throttle: 10, brake: 0 },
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
    throttle: defaults.throttle,
    brake: defaults.brake,
  }
}

export function applyGearSelection(
  currentState: ControlFormState,
  gear: Gear,
): ControlFormState {
  const defaults = getDriverInputDefaults(currentState.faultScenarioId, gear)
  return {
    ...currentState,
    gear,
    throttle: defaults.throttle,
    brake: defaults.brake,
  }
}

export function buildControlPayload(state: ControlFormState): ControlPayload {
  const scenario =
    faultScenarioDefinitions.find((item) => item.id === state.faultScenarioId) ??
    faultScenarioDefinitions[0]

  return {
    vehicleId: state.vehicleId,
    gear: state.gear,
    faultScenarioId: state.faultScenarioId,
    triggerMode: 'MANUAL_REQUEST',
    autoDetectEnabled: false,
    throttle: state.throttle,
    brake: state.brake,
    symptoms: scenario.symptoms,
  }
}
