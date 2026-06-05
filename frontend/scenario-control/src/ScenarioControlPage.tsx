import { useEffect, useMemo, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import {
  applyFaultScenarioSelection,
  applyGearSelection,
  buildControlPayload,
  defaultControlState,
  faultScenarioDefinitions,
  type FaultScenarioDefinition,
  type Gear,
} from './scenario-control'
import './App.css'

type SubmitState =
  | { type: 'idle'; message: string }
  | { type: 'success'; message: string }
  | { type: 'error'; message: string }

type ConnectionState = 'checking' | 'connected' | 'disconnected'

type FastApiValidationError = {
  detail?: Array<{
    loc?: Array<string | number>
    msg?: string
  }>
}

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

function HeatIcon() {
  return (
    <svg viewBox="0 0 24 24" className="card-icon__svg">
      <path d="M12 4v8" />
      <path d="M9 9.5a5.5 5.5 0 1 0 6 0" />
      <path d="M5 19c1.4-1.7 3.5-2.5 7-2.5s5.6.8 7 2.5" />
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
      {selected ? <StatusCheckIcon /> : <span className="fault-card__radio" aria-hidden="true" />}
    </button>
  )
}

const toValidationMessage = (body: FastApiValidationError, status: number) => {
  if (!Array.isArray(body.detail) || body.detail.length === 0) {
    return `제어 요청 거부 (${status})`
  }

  const firstError = body.detail[0]
  const field = firstError.loc?.[firstError.loc.length - 1]
  const fieldLabel =
    field === 'vehicleId'
      ? 'vehicleId'
      : field === 'throttle'
        ? 'throttle'
        : field === 'brake'
          ? 'brake'
          : field === 'gear'
            ? 'gear'
            : field === 'faultScenarioId'
              ? 'faultScenarioId'
              : typeof field === 'string'
                ? field
                : '요청 필드'

  return `${fieldLabel} 검증 실패: ${firstError.msg ?? `제어 요청 거부 (${status})`}`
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

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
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
        let message = `제어 요청 거부 (${response.status})`

        try {
          const errorBody = (await response.json()) as FastApiValidationError
          message = toValidationMessage(errorBody, response.status)
        } catch {
          // keep fallback message
        }

        setSubmitState({
          type: 'error',
          message,
        })
        return
      }

      setConnectionState('connected')
      setSubmitState({
        type: 'success',
        message: '시나리오 적용 완료',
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

  const connectionLabel =
    connectionState === 'connected'
      ? '시뮬레이터 연결됨'
      : connectionState === 'disconnected'
        ? '시뮬레이터 연결 끊김'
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

      <form className="scenario-form scenario-form--linear" onSubmit={handleSubmit}>
        <section className="section-card">
          <SectionTitle
            order={1}
            title="고장 시나리오 선택"
            caption="선택한 고장 시나리오에 따라 시뮬레이터 센서값이 변경됩니다."
          />
          <div className="fault-grid fault-grid--stacked">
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
        </section>

        <section className="section-card">
          <SectionTitle order={2} title="주행 조건 설정" />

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
