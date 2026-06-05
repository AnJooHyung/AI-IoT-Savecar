import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import {
  applyFaultScenarioSelection,
  applyGearSelection,
  buildControlPayload,
  defaultControlState,
  faultScenarioDefinitions,
  getDriverInputDefaults,
} from './scenario-control'

describe('buildControlPayload', () => {
  it('creates the default simulator payload', () => {
    expect(
      buildControlPayload({
        vehicleId: 'DIESEL-001',
        gear: 'D',
        faultScenarioId: 'EXHAUST_CATALYST_OVERHEAT',
        throttle: 45,
        brake: 0,
      }),
    ).toEqual({
      vehicleId: 'DIESEL-001',
      gear: 'D',
      faultScenarioId: 'EXHAUST_CATALYST_OVERHEAT',
      triggerMode: 'MANUAL_REQUEST',
      autoDetectEnabled: false,
      throttle: 45,
      brake: 0,
      symptoms: ['BURNING_SMELL', 'EXCESS_HEAT'],
    })
  })

  it('keeps NORMAL payload in the simulator shape', () => {
    expect(
      buildControlPayload({
        vehicleId: 'DIESEL-001',
        gear: 'P',
        faultScenarioId: 'NORMAL',
        throttle: 0,
        brake: 100,
      }),
    ).toEqual({
      vehicleId: 'DIESEL-001',
      gear: 'P',
      faultScenarioId: 'NORMAL',
      triggerMode: 'MANUAL_REQUEST',
      autoDetectEnabled: false,
      throttle: 0,
      brake: 100,
      symptoms: [],
    })
  })
})

describe('driver input defaults', () => {
  it('keeps DPF blockage out of the demo scenario options', () => {
    expect(faultScenarioDefinitions.map((scenario) => scenario.id)).toEqual([
      'NORMAL',
      'EXHAUST_CATALYST_OVERHEAT',
      'COOLING_DEGRADATION',
    ])
  })

  it('returns scenario defaults for D gear', () => {
    expect(getDriverInputDefaults('COOLING_DEGRADATION', 'D')).toEqual({
      throttle: 35,
      brake: 20,
    })
  })

  it('overrides values for parking gear', () => {
    expect(getDriverInputDefaults('EXHAUST_CATALYST_OVERHEAT', 'P')).toEqual({
      throttle: 0,
      brake: 100,
    })
  })

  it('updates form state when selecting fault and gear', () => {
    const faultState = applyFaultScenarioSelection(defaultControlState, 'COOLING_DEGRADATION')
    expect(faultState.throttle).toBe(35)
    expect(faultState.brake).toBe(20)

    const gearState = applyGearSelection(faultState, 'P')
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

  it('renders only the final presentation sections and health state', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    expect(screen.getByText('고장 시나리오 제어')).toBeInTheDocument()
    expect(screen.getByText('고장 시나리오 선택')).toBeInTheDocument()
    expect(screen.getByText('주행 조건 설정')).toBeInTheDocument()
    await waitFor(() => expect(screen.getByText('시뮬레이터 연결됨')).toBeInTheDocument())
    expect(screen.queryByRole('button', { name: 'DPF 막힘 DPF_BLOCKAGE' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '시나리오 적용' })).toBeInTheDocument()
  })

  it('submits the simulator contract payload', async () => {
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

    fireEvent.click(screen.getByRole('button', { name: '냉각 성능 저하 COOLING_DEGRADATION' }))
    fireEvent.click(screen.getByRole('button', { name: 'P' }))

    expect(screen.getByLabelText('Throttle')).toHaveValue('0')
    expect(screen.getByLabelText('Brake')).toHaveValue('100')

    fireEvent.click(screen.getByRole('button', { name: '시나리오 적용' }))

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledTimes(2)
    })

    const [, controlRequest] = fetchMock.mock.calls[1] as [string, RequestInit]
    expect(fetchMock.mock.calls[1]?.[0]).toBe('http://localhost:8000/control')
    expect(controlRequest.method).toBe('POST')
    expect(controlRequest.headers).toEqual({
      'Content-Type': 'application/json',
    })
    expect(controlRequest.signal).toBeInstanceOf(AbortSignal)
    expect(JSON.parse(String(controlRequest.body))).toEqual({
      vehicleId: 'DIESEL-001',
      gear: 'P',
      faultScenarioId: 'COOLING_DEGRADATION',
      triggerMode: 'MANUAL_REQUEST',
      autoDetectEnabled: false,
      throttle: 0,
      brake: 100,
      symptoms: ['COOLANT_WARNING', 'HEAT_BUILDUP'],
    })

    expect(screen.getByText('시나리오 적용 완료')).toBeInTheDocument()
  })

  it('shows disconnected state when health check fails', async () => {
    const fetchMock = vi.fn().mockRejectedValue(new Error('connection refused'))
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    await waitFor(() => expect(screen.getByText('시뮬레이터 연결 끊김')).toBeInTheDocument())
  })

  it('shows validation detail when control request is rejected', async () => {
    const fetchMock = vi.fn().mockImplementation((input: RequestInfo | URL) => {
      const url = String(input)
      if (url.endsWith('/health')) {
        return Promise.resolve({ ok: true })
      }
      if (url.endsWith('/control')) {
        return Promise.resolve({
          ok: false,
          status: 422,
          json: async () => ({
            detail: [{ loc: ['body', 'throttle'], msg: 'Field required' }],
          }),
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

    fireEvent.click(screen.getByRole('button', { name: '시나리오 적용' }))

    await waitFor(() => {
      expect(screen.getByText('throttle 검증 실패: Field required')).toBeInTheDocument()
    })
  })

  it('updates slider defaults when fault scenario and gear change', () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    fireEvent.click(screen.getByRole('button', { name: '냉각 성능 저하 COOLING_DEGRADATION' }))
    expect(screen.getByLabelText('Throttle')).toHaveValue('35')
    expect(screen.getByLabelText('Brake')).toHaveValue('20')

    fireEvent.click(screen.getByRole('button', { name: 'P' }))
    expect(screen.getByLabelText('Throttle')).toHaveValue('0')
    expect(screen.getByLabelText('Brake')).toHaveValue('100')

    fireEvent.click(screen.getByRole('button', { name: 'D' }))
    expect(screen.getByLabelText('Throttle')).toHaveValue('35')
    expect(screen.getByLabelText('Brake')).toHaveValue('20')
  })

  it('uses a vertical single-column layout for the main sections', () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    expect(document.querySelector('.scenario-form--linear')).not.toBeNull()
    expect(document.querySelector('.fault-grid--stacked')).not.toBeNull()
  })
})
