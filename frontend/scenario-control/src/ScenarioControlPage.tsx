import { useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import {
  applyGearSelection,
  applyScenarioSelection,
  buildControlPayload,
  defaultControlState,
  scenarioDefinitions,
  type Gear,
  type ScenarioDefinition,
} from './scenario-control'
import './App.css'

type SubmitState =
  | { type: 'idle'; message: string }
  | { type: 'success'; message: string }
  | { type: 'error'; message: string }

const gearOptions: Gear[] = ['P', 'R', 'N', 'D']

function ScenarioIcon({ scenario }: { scenario: ScenarioDefinition }) {
  const iconMap = {
    NORMAL: '✓',
    SMELL_EXHAUST: '✓',
    SMELL_BURNING: '🔥',
    SMELL_FUEL: '⛽',
  } as const

  return <span className={`scenario-card__icon scenario-card__icon--${scenario.accent}`}>{iconMap[scenario.id]}</span>
}

function PayloadPreview({ payload }: { payload: ReturnType<typeof buildControlPayload> }) {
  const lines = useMemo(() => JSON.stringify(payload, null, 2).split('\n'), [payload])

  return (
    <pre className="payload-preview" aria-label="전송 Payload">
      {lines.map((line, index) => {
        const parts = line.match(/^(\s*)"([^"]+)":\s(.*?)(,)?$/)
        if (!parts) {
          return (
            <div key={`${line}-${index}`} className="payload-preview__line">
              <span className="payload-preview__plain">{line}</span>
            </div>
          )
        }

        const [, indent, key, rawValue, comma = ''] = parts
        const isString = rawValue.startsWith('"')
        const valueClass = isString
          ? 'payload-preview__value payload-preview__value--string'
          : 'payload-preview__value payload-preview__value--number'

        return (
          <div key={`${key}-${index}`} className="payload-preview__line">
            <span className="payload-preview__plain">{indent}</span>
            <span className="payload-preview__key">"{key}"</span>
            <span className="payload-preview__plain">: </span>
            <span className={valueClass}>
              {rawValue}
              {comma}
            </span>
          </div>
        )
      })}
    </pre>
  )
}

export function ScenarioControlPage() {
  const [formState, setFormState] = useState(defaultControlState)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [submitState, setSubmitState] = useState<SubmitState>({
    type: 'idle',
    message: '',
  })

  const payload = useMemo(() => buildControlPayload(formState), [formState])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setIsSubmitting(true)
    setSubmitState({ type: 'idle', message: '' })

    try {
      const response = await fetch('http://localhost:8000/control', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify(payload),
      })

      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`)
      }

      setSubmitState({
        type: 'success',
        message: '전송 성공',
      })
    } catch {
      setSubmitState({
        type: 'error',
        message: '전송 실패',
      })
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="scenario-page">
      <header className="scenario-header">
        <h1 className="scenario-header__title">시나리오 생성 웹</h1>
        <div className="connection-badge" aria-label="시뮬레이터 연결됨">
          <span className="connection-badge__dot" />
          <span>시뮬레이터 연결됨</span>
        </div>
      </header>

      <form className="scenario-layout" onSubmit={handleSubmit}>
        <section className="scenario-layout__left">
          <div className="panel">
            <div className="panel__title-row">
              <span className="panel__emoji panel__emoji--blue">📄</span>
              <h2 className="panel__title">시나리오 선택</h2>
            </div>

            <div className="scenario-grid">
              {scenarioDefinitions.map((scenario) => {
                const isSelected = scenario.id === formState.scenarioId

                return (
                  <button
                    key={scenario.id}
                    type="button"
                    className={`scenario-card${isSelected ? ' scenario-card--selected' : ''}`}
                    aria-label={`${scenario.label} ${scenario.chip}`}
                    onClick={() => setFormState((current) => applyScenarioSelection(current, scenario.id))}
                  >
                    <div className="scenario-card__top">
                      <ScenarioIcon scenario={scenario} />
                      {isSelected ? <span className="scenario-card__check">✓</span> : null}
                    </div>
                    <div className="scenario-card__label">{scenario.label}</div>
                    <div className="scenario-card__description">{scenario.description}</div>
                    <div className={`scenario-card__chip scenario-card__chip--${scenario.accent}`}>{scenario.chip}</div>
                  </button>
                )
              })}
            </div>
          </div>

          <div className="panel panel--compact">
            <div className="panel__title-row">
              <span className="panel__emoji panel__emoji--blue">⛓</span>
              <h2 className="panel__title">기어 선택</h2>
            </div>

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

          <div className="panel panel--compact">
            <div className="panel__title-row">
              <span className="panel__emoji panel__emoji--blue">⊕</span>
              <h2 className="panel__title">운전자 조작</h2>
            </div>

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
                <span className="slider-row__value">{formState.throttle}</span>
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
                <span className="slider-row__value">{formState.brake}</span>
              </label>
            </div>
          </div>

          <div className="submit-block">
            <button
              aria-label="시나리오 적용"
              className="submit-button"
              type="submit"
              disabled={isSubmitting}
            >
              <span className="submit-button__icon">▶</span>
              <span>{isSubmitting ? '전송 중...' : '시나리오 적용'}</span>
            </button>

            {submitState.message ? (
              <p className={`submit-state submit-state--${submitState.type}`}>{submitState.message}</p>
            ) : null}
          </div>
        </section>

        <section className="panel payload-panel">
          <div className="panel__title-row">
            <span className="panel__emoji panel__emoji--blue">{'</>'}</span>
            <h2 className="panel__title">전송 Payload</h2>
          </div>

          <div className="payload-panel__box">
            <PayloadPreview payload={payload} />
          </div>
        </section>
      </form>
    </div>
  )
}
