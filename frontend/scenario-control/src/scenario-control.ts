export type ScenarioId =
  | 'NORMAL'
  | 'SMELL_EXHAUST'
  | 'SMELL_BURNING'
  | 'SMELL_FUEL'

export type Gear = 'P' | 'R' | 'N' | 'D'

export type ScenarioDefinition = {
  id: ScenarioId
  label: string
  description: string
  chip: string
  accent: 'green' | 'blue' | 'orange' | 'purple'
}

export type ControlFormState = {
  gear: Gear
  scenarioId: ScenarioId
  throttle: number
  brake: number
}

export type ControlPayload = {
  vehicleId: string
  gear: Gear
  scenarioId: ScenarioId
  scenarioLabel: string
  scenarioActive: boolean
  throttle: number
  brake: number
}

export type DriverInputDefaults = {
  throttle: number
  brake: number
}

export const scenarioDefinitions: ScenarioDefinition[] = [
  {
    id: 'NORMAL',
    label: '정상 주행',
    description: '정상 상태 복귀',
    chip: 'NORMAL',
    accent: 'green',
  },
  {
    id: 'SMELL_EXHAUST',
    label: '매캐한 배기가스 냄새',
    description: 'DPF, EGR, 배기압',
    chip: 'SMELL_EXHAUST',
    accent: 'blue',
  },
  {
    id: 'SMELL_BURNING',
    label: '타는 냄새',
    description: '과열, 벨트, 브레이크',
    chip: 'SMELL_BURNING',
    accent: 'orange',
  },
  {
    id: 'SMELL_FUEL',
    label: '연료 냄새',
    description: '누유, 분사 이상',
    chip: 'SMELL_FUEL',
    accent: 'purple',
  },
]

const scenarioLabelById = Object.fromEntries(
  scenarioDefinitions.map((scenario) => [scenario.id, scenario.label]),
) as Record<ScenarioId, string>

export const defaultControlState: ControlFormState = {
  gear: 'D',
  scenarioId: 'SMELL_EXHAUST',
  throttle: 45,
  brake: 0,
}

const scenarioDriverDefaults: Record<ScenarioId, DriverInputDefaults> = {
  NORMAL: { throttle: 25, brake: 0 },
  SMELL_EXHAUST: { throttle: 45, brake: 0 },
  SMELL_BURNING: { throttle: 35, brake: 20 },
  SMELL_FUEL: { throttle: 30, brake: 0 },
}

const gearDriverOverrides: Partial<Record<Gear, DriverInputDefaults>> = {
  P: { throttle: 0, brake: 100 },
  N: { throttle: 10, brake: 0 },
  R: { throttle: 10, brake: 0 },
}

export function getDriverInputDefaults(scenarioId: ScenarioId, gear: Gear): DriverInputDefaults {
  if (gear === 'D') {
    return scenarioDriverDefaults[scenarioId]
  }

  return gearDriverOverrides[gear] ?? scenarioDriverDefaults[scenarioId]
}

export function applyScenarioSelection(
  currentState: ControlFormState,
  scenarioId: ScenarioId,
): ControlFormState {
  const defaults = getDriverInputDefaults(scenarioId, currentState.gear)
  return {
    ...currentState,
    scenarioId,
    throttle: defaults.throttle,
    brake: defaults.brake,
  }
}

export function applyGearSelection(currentState: ControlFormState, gear: Gear): ControlFormState {
  const defaults = getDriverInputDefaults(currentState.scenarioId, gear)
  return {
    ...currentState,
    gear,
    throttle: defaults.throttle,
    brake: defaults.brake,
  }
}

export function buildControlPayload(state: ControlFormState): ControlPayload {
  return {
    vehicleId: 'DIESEL-001',
    gear: state.gear,
    scenarioId: state.scenarioId,
    scenarioLabel: scenarioLabelById[state.scenarioId],
    scenarioActive: state.scenarioId !== 'NORMAL',
    throttle: state.throttle,
    brake: state.brake,
  }
}
