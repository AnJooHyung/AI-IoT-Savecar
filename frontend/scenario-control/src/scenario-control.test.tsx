import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import {
  applyGearSelection,
  applyScenarioSelection,
  buildControlPayload,
  defaultControlState,
  getDriverInputDefaults,
} from './scenario-control'

describe('buildControlPayload', () => {
  it('creates the default exhaust payload', () => {
    expect(
      buildControlPayload({
        gear: 'D',
        scenarioId: 'SMELL_EXHAUST',
        throttle: 45,
        brake: 0,
      }),
    ).toEqual({
      vehicleId: 'DIESEL-001',
      gear: 'D',
      scenarioId: 'SMELL_EXHAUST',
      scenarioLabel: '매캐한 배기가스 냄새',
      scenarioActive: true,
      throttle: 45,
      brake: 0,
    })
  })

  it('marks NORMAL as inactive', () => {
    expect(
      buildControlPayload({
        gear: 'P',
        scenarioId: 'NORMAL',
        throttle: 20,
        brake: 10,
      }).scenarioActive,
    ).toBe(false)
  })
})

describe('driver input defaults', () => {
  it('returns scenario defaults for D gear', () => {
    expect(getDriverInputDefaults('SMELL_BURNING', 'D')).toEqual({
      throttle: 35,
      brake: 20,
    })
  })

  it('overrides values for parking gear', () => {
    expect(getDriverInputDefaults('SMELL_EXHAUST', 'P')).toEqual({
      throttle: 0,
      brake: 100,
    })
  })

  it('updates form state when selecting scenario and gear', () => {
    const scenarioState = applyScenarioSelection(defaultControlState, 'SMELL_FUEL')
    expect(scenarioState.throttle).toBe(30)
    expect(scenarioState.brake).toBe(0)

    const gearState = applyGearSelection(scenarioState, 'P')
    expect(gearState).toMatchObject({
      gear: 'P',
      throttle: 0,
      brake: 100,
    })
  })
})

describe('scenario control page', () => {
  afterEach(() => {
    cleanup()
    vi.restoreAllMocks()
  })

  it('renders the default selection and payload preview', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    expect(screen.getByText('시나리오 생성 웹')).toBeInTheDocument()
    await waitFor(() => expect(screen.getByText('시뮬레이터 연결됨')).toBeInTheDocument())
    expect(screen.getByLabelText('전송 Payload')).toHaveTextContent('"scenarioId": "SMELL_EXHAUST"')
    expect(screen.getByLabelText('전송 Payload')).toHaveTextContent('"scenarioActive": true')
  })

  it('updates payload preview and submits to the simulator', async () => {
    const fetchMock = vi.fn().mockImplementation((input: RequestInfo | URL) => {
      const url = String(input)
      if (url.endsWith('/health')) {
        return Promise.resolve({ ok: true })
      }
      if (url.endsWith('/control')) {
        return Promise.resolve({
          ok: true,
          json: async () => ({ accepted: true }),
        })
      }
      return Promise.reject(new Error('unexpected request'))
    })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    fireEvent.click(screen.getByRole('button', { name: '정상 주행 NORMAL' }))
    fireEvent.click(screen.getByRole('button', { name: 'P' }))

    expect(screen.getByLabelText('Throttle')).toHaveValue('0')
    expect(screen.getByLabelText('Brake')).toHaveValue('100')

    fireEvent.click(screen.getByRole('button', { name: '시나리오 적용' }))

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith('http://localhost:8000/control', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          vehicleId: 'DIESEL-001',
          gear: 'P',
          scenarioId: 'NORMAL',
          scenarioLabel: '정상 주행',
          scenarioActive: false,
          throttle: 0,
          brake: 100,
        }),
        signal: expect.any(AbortSignal),
      })
    })

    expect(screen.getByText('전송 성공')).toBeInTheDocument()
  })

  it('shows disconnected state when health check fails', async () => {
    const fetchMock = vi.fn().mockRejectedValue(new Error('connection refused'))
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    await waitFor(() => expect(screen.getByText('시뮬레이터 연결 안 됨')).toBeInTheDocument())
  })
})
