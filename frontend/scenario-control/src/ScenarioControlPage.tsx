import { useEffect, useMemo, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import {
  applyFaultScenarioSelection,
  applyGearSelection,
  applySymptomSelection,
  applyTriggerModeSelection,
  buildControlPayload,
  defaultControlState,
  faultScenarioDefinitions,
  symptomDefinitions,
  triggerModeDefinitions,
  type FaultScenarioDefinition,
  type Gear,
  type SymptomDefinition,
  type TriggerModeDefinition,
} from './scenario-control'
import './App.css'

type SubmitState =
  | { type: 'idle'; message: string }
  | { type: 'success'; message: string }
  | { type: 'error'; message: string }

type ConnectionState = 'checking' | 'connected' | 'disconnected'

const gearOptions: Gear[] = ['P', 'R', 'N', 'D']
const SIMULATOR_BASE_URL = (
  import.meta.env.VITE_SIMULATOR_BASE_URL ||
  `http://${window.location.hostname || '127.0.0.1'}:8000`
).replace(/\/$/, '')
const REQUEST_TIMEOUT_MS = 5000

function SectionTitle({
  order,
  title,
  caption,
}: {
  order: number
  title: string
  caption?: string
}) {
  return (
    <div className="section-heading">
      <div className="section-heading__main">
        <span className="section-heading__badge">{order}</span>
        <h2 className="section-heading__title">{title}</h2>
      </div>
      {caption ? <p className="section-heading__caption">{caption}</p> : null}
    </div>
  )
}

function StatusCheckIcon() {
  return (
    <span className="selection-check" aria-hidden="true">
      <svg viewBox="0 0 24 24" className="selection-check__icon">
        <path d="M7 12.5 10.2 15.7 17 9" />
      </svg>
    </span>
  )
}

function EngineIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M4 10h2V8.5A1.5 1.5 0 0 1 7.5 7H14l2 2h2.5A1.5 1.5 0 0 1 20 10.5V15a2 2 0 0 1-2 2h-1.5A2.5 2.5 0 0 1 14 19.5 2.5 2.5 0 0 1 11.5 17H9a2.5 2.5 0 0 1-5 0H3" />
      <path d="M8 7V5h3" />
      <circle cx="6.5" cy="17" r="1.5" />
      <circle cx="14" cy="17" r="1.5" />
    </svg>
  )
}

function FilterIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M8 4v2M8 18v2M4 8h2M18 8h2M8 10v4M10 8h4M14 6v12M6 14h4M6 8h4M10 16h8M16 6h2M16 10h2M16 14h2M16 18h2" />
    </svg>
  )
}

function HeatIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M12 4v8" />
      <path d="M9 9.5a5.5 5.5 0 1 0 6 0" />
      <path d="M5 19c1.4-1.7 3.5-2.5 7-2.5s5.6.8 7 2.5" />
    </svg>
  )
}

function SmokeIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M8 20c-2-1.5-2-4 0-5.5" />
      <path d="M12 20c-2-1.8-2-4.7 0-6.5" />
      <path d="M16 20c-2-2.1-2-5.2 0-7.5" />
    </svg>
  )
}

function FlameIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M12 3c1 3-1 4.5-1 6.8 0 1.2.8 2.2 2 2.2 1.4 0 2-1.3 2-2.8 2.3 1.6 4 4 4 6.8A7 7 0 1 1 8.6 8.7c.3 1.3 1.3 2.3 2.6 2.3 1.6 0 2.8-1.4 2.8-3.2 0-1.7-.7-3.2-2-4.8Z" />
    </svg>
  )
}

function VibrationIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M3 13h2l2-4 4 8 2-4h3l2-3 2 6h1" />
    </svg>
  )
}

function NoiseIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M4 10h4l5-4v12l-5-4H4Z" />
      <path d="M17 9a4 4 0 0 1 0 6" />
      <path d="M19.5 6.5a7 7 0 0 1 0 11" />
    </svg>
  )
}

function SlowCarIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M5 15V9.8A1.8 1.8 0 0 1 6.4 8l1.5-.3 1.1-2A1.8 1.8 0 0 1 10.6 5h2.8a1.8 1.8 0 0 1 1.6.8l1.1 2 1.5.3A1.8 1.8 0 0 1 19 9.8V15" />
      <path d="M7 15a2 2 0 1 0 0 4 2 2 0 0 0 0-4Zm10 0a2 2 0 1 0 0 4 2 2 0 0 0 0-4Z" />
      <path d="M2 12h3M20 12h2M20 8l2-2" />
    </svg>
  )
}

function AutoDetectIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M12 5v14" />
      <path d="M7 10a5 5 0 0 0 0 4" />
      <path d="M17 10a5 5 0 0 1 0 4" />
      <path d="M3 12a9 9 0 0 1 18 0" />
      <circle cx="12" cy="12" r="1.5" />
    </svg>
  )
}

function ManualRequestIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <circle cx="12" cy="8" r="3.2" />
      <path d="M6.5 19a5.5 5.5 0 0 1 11 0" />
    </svg>
  )
}

function LayersIcon() {
  return (
    <svg viewBox="0 0 24 24" className="action-button__icon">
      <path d="m12 5 8 4-8 4-8-4 8-4Z" />
      <path d="m4 13 8 4 8-4" />
      <path d="m4 17 8 4 8-4" />
    </svg>
  )
}

function NoteIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M8 4h8l4 4v10a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z" />
      <path d="M16 4v4h4" />
      <path d="M9 12h6M9 16h4" />
    </svg>
  )
}

function FaultScenarioCard({
  scenario,
  selected,
  onClick,
}: {
  scenario: FaultScenarioDefinition
  selected: boolean
  onClick: () => void
}) {
  const iconMap: Record<FaultScenarioDefinition['id'], ReactNode> = {
    NORMAL: <EngineIcon />,
    DPF_BLOCKAGE: <FilterIcon />,
    EXHAUST_CATALYST_OVERHEAT: <HeatIcon />,
    COOLING_DEGRADATION: <HeatIcon />,
  }

  return (
    <button
      type="button"
      className={`fault-card${selected ? ' fault-card--selected' : ''}`}
      aria-label={`${scenario.label} ${scenario.id}`}
      onClick={onClick}
    >
      <span className={`card-icon card-icon--${scenario.accent}`}>{iconMap[scenario.id]}</span>
      <span className="fault-card__content">
        <span className="fault-card__label">{scenario.label}</span>
        <span className="fault-card__description">{scenario.description}</span>
        <span className={`fault-card__chip fault-card__chip--${scenario.accent}`}>
          {scenario.chip}
        </span>
      </span>
      {selected ? <StatusCheckIcon /> : null}
    </button>
  )
}

function SymptomCard({
  symptom,
  selected,
  onClick,
}: {
  symptom: SymptomDefinition
  selected: boolean
  onClick: () => void
}) {
  const iconMap: Record<SymptomDefinition['id'], ReactNode> = {
    EXHAUST_SMELL: <SmokeIcon />,
    BURNING_SMELL: <FlameIcon />,
    VIBRATION: <VibrationIcon />,
    NOISE: <NoiseIcon />,
    POOR_ACCELERATION: <SlowCarIcon />,
  }

  return (
    <button
      type="button"
      className={`symptom-card${selected ? ' symptom-card--selected' : ''}`}
      aria-label={symptom.label}
      onClick={onClick}
    >
      <span className={`card-icon card-icon--${symptom.accent}`}>{iconMap[symptom.id]}</span>
      <span className="symptom-card__label">{symptom.label}</span>
      {selected ? <StatusCheckIcon /> : null}
    </button>
  )
}

function SymptomOptionalCard({
  selected,
  disabled,
  onClick,
}: {
  selected: boolean
  disabled: boolean
  onClick: () => void
}) {
  return (
    <button
      type="button"
      className={`symptom-optional-card${selected ? ' symptom-optional-card--selected' : ''}`}
      aria-label="선택 안 함"
      disabled={disabled}
      onClick={onClick}
    >
      <span className="card-icon card-icon--slate">
        <NoteIcon />
      </span>
      <span className="symptom-optional-card__content">
        <span className="symptom-optional-card__label">선택 안 함</span>
        <span className="symptom-optional-card__description">
          AUTO_DETECT에서는 운전자 증상 없이도 자동 감지가 가능합니다.
        </span>
      </span>
      {selected ? <StatusCheckIcon /> : null}
    </button>
  )
}

function TriggerModeCard({
  mode,
  selected,
  onClick,
}: {
  mode: TriggerModeDefinition
  selected: boolean
  onClick: () => void
}) {
  const icon = mode.id === 'AUTO_DETECT' ? <AutoDetectIcon /> : <ManualRequestIcon />

  return (
    <button
      type="button"
      className={`trigger-card${selected ? ' trigger-card--selected' : ''}`}
      aria-label={mode.label}
      onClick={onClick}
    >
      <span className="card-icon card-icon--blue">{icon}</span>
      <span className="trigger-card__content">
        <span className={`trigger-card__label${selected ? ' trigger-card__label--selected' : ''}`}>
          {mode.label}
        </span>
        <span className="trigger-card__description">{mode.description}</span>
      </span>
      {selected ? <StatusCheckIcon /> : <span className="trigger-card__radio" aria-hidden="true" />}
    </button>
  )
}

export function ScenarioControlPage() {
  const [formState, setFormState] = useState(defaultControlState)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [connectionState, setConnectionState] = useState<ConnectionState>('checking')
  const [submitState, setSubmitState] = useState<SubmitState>({
    type: 'idle',
    message: '',
  })

  const payload = useMemo(() => buildControlPayload(formState), [formState])
  const isManualRequest = formState.triggerMode === 'MANUAL_REQUEST'

  useEffect(() => {
    let active = true

    const checkHealth = async () => {
      try {
        const response = await fetch(`${SIMULATOR_BASE_URL}/health`)
        if (!active) {
          return
        }
        setConnectionState(response.ok ? 'connected' : 'disconnected')
      } catch {
        if (active) {
          setConnectionState('disconnected')
        }
      }
    }

    void checkHealth()
    const timer = window.setInterval(() => {
      void checkHealth()
    }, 4000)

    return () => {
      active = false
      window.clearInterval(timer)
    }
  }, [])

  async function sendControl(message: string) {
    setIsSubmitting(true)
    setSubmitState({ type: 'idle', message: '' })

    const controller = new AbortController()
    const timeoutId = window.setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)

    try {
      const response = await fetch(`${SIMULATOR_BASE_URL}/control`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify(payload),
        signal: controller.signal,
      })

      if (!response.ok) {
        setSubmitState({
          type: 'error',
          message: `제어 요청 거부 (${response.status})`,
        })
        return
      }

      setConnectionState('connected')
      setSubmitState({
        type: 'success',
        message,
      })
    } catch (error) {
      setConnectionState('disconnected')
      setSubmitState({
        type: 'error',
        message:
          error instanceof DOMException && error.name === 'AbortError'
            ? '시뮬레이터 응답 시간 초과'
            : '시뮬레이터 미연결 또는 응답 없음',
      })
    } finally {
      window.clearTimeout(timeoutId)
      setIsSubmitting(false)
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (isManualRequest && payload.symptoms.length === 0) {
      setSubmitState({
        type: 'error',
        message: '운전자 체감 이상을 선택해주세요.',
      })
      return
    }
    await sendControl('시나리오 적용 완료')
  }

  const connectionLabel =
    connectionState === 'connected'
      ? '시뮬레이터 연결됨'
      : connectionState === 'disconnected'
        ? '시뮬레이터 연결 안 됨'
        : '시뮬레이터 확인 중'

  return (
    <div className="scenario-page">
      <header className="scenario-header">
        <div className="scenario-header__brand">
          <span className="scenario-header__logo" aria-hidden="true">
            <EngineIcon />
          </span>
          <h1 className="scenario-header__title">고장 시나리오 제어</h1>
        </div>
        <div className="connection-badge" aria-label={connectionLabel}>
          <span className="connection-badge__dot" />
          <span>{connectionLabel}</span>
        </div>
      </header>

      <form className="scenario-form" onSubmit={handleSubmit}>
        <section className="top-grid">
          <div className="section-card">
            <SectionTitle
              order={1}
              title="고장 시나리오 선택"
              caption="선택한 고장 시나리오에 따라 시뮬레이터 센서값이 변경됩니다."
            />
            <div className="fault-grid">
              {faultScenarioDefinitions.map((scenario) => (
                <FaultScenarioCard
                  key={scenario.id}
                  scenario={scenario}
                  selected={scenario.id === formState.faultScenarioId}
                  onClick={() =>
                    setFormState((current) => applyFaultScenarioSelection(current, scenario.id))
                  }
                />
              ))}
            </div>
          </div>

          <div className="section-card section-card--aside">
            <SectionTitle
              order={2}
              title="운전자 체감 이상 기록"
              caption="진단 요청 시 함께 전달되는 증상 정보입니다. 센서값을 직접 바꾸는 값이 아니라 설명용 metadata입니다."
            />
            <SymptomOptionalCard
              selected={formState.symptomId === null}
              disabled={isManualRequest}
              onClick={() => setFormState((current) => applySymptomSelection(current, null))}
            />
            <div className="symptom-grid">
              {symptomDefinitions.map((symptom) => (
                <SymptomCard
                  key={symptom.id}
                  symptom={symptom}
                  selected={symptom.id === formState.symptomId}
                  onClick={() =>
                    setFormState((current) => applySymptomSelection(current, symptom.id))
                  }
                />
              ))}
            </div>
          </div>
        </section>

        <section className="section-card">
          <SectionTitle order={3} title="진단 시작 방식" />
          <div className="trigger-grid">
            {triggerModeDefinitions.map((mode) => (
              <TriggerModeCard
                key={mode.id}
                mode={mode}
                selected={mode.id === formState.triggerMode}
                onClick={() =>
                  setFormState((current) => applyTriggerModeSelection(current, mode.id))
                }
              />
            ))}
          </div>
          <div className="trigger-guide">
            <p className="trigger-guide__text">
              <strong>AUTO_DETECT</strong>는 센서 데이터를 10초마다 자동 전송합니다.
            </p>
            <p className="trigger-guide__text">
              <strong>MANUAL_REQUEST</strong>는 운전자가 느낀 증상을 함께 전달하는 요청이며,
              별도 수동 진단 엔진이나 별도 manual trigger를 만들지 않습니다.
            </p>
          </div>
        </section>

        <section className="section-card">
          <SectionTitle order={4} title="주행 조건 설정" caption="시뮬레이터에 적용될 현재 주행 조건" />
          <div className="slider-group">
            <label className="slider-row">
              <span className="slider-row__label">Throttle</span>
              <input
                aria-label="Throttle"
                className="slider-row__input"
                type="range"
                min="0"
                max="100"
                style={{ ['--fill' as string]: `${formState.throttle}%` }}
                value={formState.throttle}
                onChange={(event) =>
                  setFormState((current) => ({
                    ...current,
                    throttle: Number(event.target.value),
                  }))
                }
              />
              <span className="slider-row__value">{formState.throttle}%</span>
            </label>

            <label className="slider-row">
              <span className="slider-row__label">Brake</span>
              <input
                aria-label="Brake"
                className="slider-row__input"
                type="range"
                min="0"
                max="100"
                style={{ ['--fill' as string]: `${formState.brake}%` }}
                value={formState.brake}
                onChange={(event) =>
                  setFormState((current) => ({
                    ...current,
                    brake: Number(event.target.value),
                  }))
                }
              />
              <span className="slider-row__value">{formState.brake}%</span>
            </label>
          </div>

          <div className="gear-panel">
            <span className="gear-panel__label">기어 선택</span>
            <div className="gear-grid">
              {gearOptions.map((gear) => (
                <button
                  key={gear}
                  type="button"
                  className={`gear-button${gear === formState.gear ? ' gear-button--selected' : ''}`}
                  aria-label={gear}
                  onClick={() => setFormState((current) => applyGearSelection(current, gear))}
                >
                  {gear}
                </button>
              ))}
            </div>
          </div>
        </section>

        <section className="action-row">
          <button
            type="submit"
            className="action-button action-button--primary"
            disabled={isSubmitting}
          >
            <LayersIcon />
            <span>{isSubmitting ? '전송 중...' : '시나리오 적용'}</span>
          </button>
        </section>

        {submitState.message ? (
          <p className={`submit-state submit-state--${submitState.type}`}>{submitState.message}</p>
        ) : null}
      </form>
    </div>
  )
}
