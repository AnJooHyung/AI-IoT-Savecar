export type FaultScenarioId =
  | 'NORMAL'
  | 'DPF_BLOCKAGE'
  | 'EXHAUST_CATALYST_OVERHEAT'
  | 'COOLING_DEGRADATION'

export type SymptomId =
  | 'EXHAUST_SMELL'
  | 'BURNING_SMELL'
  | 'VIBRATION'
  | 'NOISE'
  | 'POOR_ACCELERATION'

export type TriggerMode = 'AUTO_DETECT' | 'MANUAL_REQUEST'

export type Gear = 'P' | 'R' | 'N' | 'D'

export type FaultScenarioDefinition = {
  id: FaultScenarioId
  label: string
  description: string
  chip: string
  accent: 'green' | 'blue' | 'orange'
}

export type SymptomDefinition = {
  id: SymptomId
  label: string
  accent: 'blue' | 'orange' | 'slate'
}

export type TriggerModeDefinition = {
  id: TriggerMode
  label: string
  description: string
}

export type ControlFormState = {
  gear: Gear
  faultScenarioId: FaultScenarioId
  symptomId: SymptomId | null
  triggerMode: TriggerMode
  throttle: number
  brake: number
}

export type ControlPayload = {
  vehicleId: string
  gear: Gear
  faultScenarioId: FaultScenarioId
  symptoms: SymptomId[]
  triggerMode: TriggerMode
  autoDetectEnabled: boolean
  throttle: number
  brake: number
  scenarioId: 'NORMAL' | 'SMELL_EXHAUST' | 'SMELL_BURNING' | 'SMELL_FUEL'
  scenarioLabel: string
  scenarioActive: boolean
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
  },
  {
    id: 'DPF_BLOCKAGE',
    label: 'DPF 막힘',
    description: '차압 증가',
    chip: 'DPF_BLOCKAGE',
    accent: 'blue',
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

export const symptomDefinitions: SymptomDefinition[] = [
  { id: 'EXHAUST_SMELL', label: '매연, 배기가스 냄새', accent: 'blue' },
  { id: 'BURNING_SMELL', label: '타는 냄새', accent: 'orange' },
  { id: 'VIBRATION', label: '진동 증가', accent: 'slate' },
  { id: 'NOISE', label: '소음', accent: 'slate' },
  { id: 'POOR_ACCELERATION', label: '차량 응답 둔감', accent: 'slate' },
]

export const triggerModeDefinitions: TriggerModeDefinition[] = [
  {
    id: 'AUTO_DETECT',
    label: '센서 기반 자동 감지',
    description: '센서 데이터를 10초마다 자동 전송',
  },
  {
    id: 'MANUAL_REQUEST',
    label: '운전자 체감 이상 포함 요청',
    description: '운전자가 느낀 증상을 함께 전달',
  },
]

const faultLabelById = Object.fromEntries(
  faultScenarioDefinitions.map((scenario) => [scenario.id, scenario.label]),
) as Record<FaultScenarioId, string>

const legacyScenarioIdByFaultId: Record<ControlFormState['faultScenarioId'], ControlPayload['scenarioId']> = {
  NORMAL: 'NORMAL',
  DPF_BLOCKAGE: 'SMELL_EXHAUST',
  EXHAUST_CATALYST_OVERHEAT: 'SMELL_BURNING',
  COOLING_DEGRADATION: 'SMELL_BURNING',
}

export const defaultControlState: ControlFormState = {
  gear: 'D',
  faultScenarioId: 'DPF_BLOCKAGE',
  symptomId: 'EXHAUST_SMELL',
  triggerMode: 'MANUAL_REQUEST',
  throttle: 45,
  brake: 0,
}

const scenarioDriverDefaults: Record<FaultScenarioId, DriverInputDefaults> = {
  NORMAL: { throttle: 25, brake: 0 },
  DPF_BLOCKAGE: { throttle: 45, brake: 0 },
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

export function applySymptomSelection(
  currentState: ControlFormState,
  symptomId: SymptomId | null,
): ControlFormState {
  return {
    ...currentState,
    symptomId,
  }
}

export function applyTriggerModeSelection(
  currentState: ControlFormState,
  triggerMode: TriggerMode,
): ControlFormState {
  return {
    ...currentState,
    triggerMode,
  }
}

export function applyGearSelection(currentState: ControlFormState, gear: Gear): ControlFormState {
  const defaults = getDriverInputDefaults(currentState.faultScenarioId, gear)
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
    faultScenarioId: state.faultScenarioId,
    symptoms: state.symptomId ? [state.symptomId] : [],
    triggerMode: state.triggerMode,
    autoDetectEnabled: state.triggerMode === 'AUTO_DETECT',
    throttle: state.throttle,
    brake: state.brake,
    scenarioId: legacyScenarioIdByFaultId[state.faultScenarioId],
    scenarioLabel: faultLabelById[state.faultScenarioId],
    scenarioActive: state.faultScenarioId !== 'NORMAL',
  }
}
