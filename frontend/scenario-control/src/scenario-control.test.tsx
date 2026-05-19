import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import {
  applyFaultScenarioSelection,
  applyGearSelection,
  applySymptomSelection,
  applyTriggerModeSelection,
  buildControlPayload,
  defaultControlState,
  getDriverInputDefaults,
} from './scenario-control'

describe('buildControlPayload', () => {
  it('creates the default simulator payload', () => {
    expect(
      buildControlPayload({
        gear: 'D',
        faultScenarioId: 'EXHAUST_CATALYST_OVERHEAT',
        symptomId: 'EXHAUST_SMELL',
        triggerMode: 'MANUAL_REQUEST',
        throttle: 45,
        brake: 0,
      }),
    ).toEqual({
      vehicleId: 'DIESEL-001',
      gear: 'D',
      faultScenarioId: 'EXHAUST_CATALYST_OVERHEAT',
      symptoms: ['EXHAUST_SMELL'],
      triggerMode: 'MANUAL_REQUEST',
      autoDetectEnabled: false,
      throttle: 45,
      brake: 0,
      scenarioId: 'SMELL_BURNING',
      scenarioLabel: '배기/촉매 과열',
      scenarioActive: true,
    })
  })

  it('marks NORMAL as inactive and enables auto detect when selected', () => {
    expect(
      buildControlPayload({
        gear: 'P',
        faultScenarioId: 'NORMAL',
        symptomId: 'NOISE',
        triggerMode: 'AUTO_DETECT',
        throttle: 0,
        brake: 100,
      }),
    ).toMatchObject({
      autoDetectEnabled: true,
      scenarioActive: false,
      scenarioId: 'NORMAL',
    })
  })
})

describe('driver input defaults', () => {
  it('returns scenario defaults for D gear', () => {
    expect(getDriverInputDefaults('COOLING_DEGRADATION', 'D')).toEqual({
      throttle: 35,
      brake: 20,
    })
  })

  it('overrides values for parking gear', () => {
    expect(getDriverInputDefaults('DPF_BLOCKAGE', 'P')).toEqual({
      throttle: 0,
      brake: 100,
    })
  })

  it('updates form state when selecting fault, symptom, trigger mode, and gear', () => {
    const faultState = applyFaultScenarioSelection(defaultControlState, 'COOLING_DEGRADATION')
    expect(faultState.throttle).toBe(35)
    expect(faultState.brake).toBe(20)

    const symptomState = applySymptomSelection(faultState, 'NOISE')
    expect(symptomState.symptomId).toBe('NOISE')

    const triggerState = applyTriggerModeSelection(symptomState, 'AUTO_DETECT')
    expect(triggerState.triggerMode).toBe('AUTO_DETECT')

    const gearState = applyGearSelection(triggerState, 'P')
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

  it('renders the default diesel diagnosis layout and health state', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    expect(screen.getByText('고장 시나리오 제어')).toBeInTheDocument()
    expect(screen.getByText('고장 시나리오 선택')).toBeInTheDocument()
    await waitFor(() => expect(screen.getByText('시뮬레이터 연결됨')).toBeInTheDocument())
    expect(screen.getByRole('button', { name: '진단 시작' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '시나리오 적용' })).toBeInTheDocument()
  })

  it('submits the updated payload to the simulator', async () => {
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

    fireEvent.click(screen.getByRole('button', { name: '냉각성능 저하 COOLING_DEGRADATION' }))
    fireEvent.click(screen.getByRole('button', { name: '소음' }))
    fireEvent.click(screen.getByRole('button', { name: '센서 기반 자동 감지' }))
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
          faultScenarioId: 'COOLING_DEGRADATION',
          symptoms: ['NOISE'],
          triggerMode: 'AUTO_DETECT',
          autoDetectEnabled: true,
          throttle: 0,
          brake: 100,
          scenarioId: 'SMELL_BURNING',
          scenarioLabel: '냉각성능 저하',
          scenarioActive: true,
        }),
        signal: expect.any(AbortSignal),
      })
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

    await waitFor(() => expect(screen.getByText('시뮬레이터 연결 안 됨')).toBeInTheDocument())
  })

  it('requests manual diagnosis through the backend endpoint', async () => {
    const fetchMock = vi.fn().mockImplementation((input: RequestInfo | URL) => {
      const url = String(input)
      if (url.endsWith('/health')) {
        return Promise.resolve({ ok: true })
      }
      if (url.endsWith('/api/dashboard/diagnosis/request')) {
        return Promise.resolve({ ok: true })
      }
      return Promise.reject(new Error('unexpected request'))
    })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    fireEvent.click(screen.getByRole('button', { name: '진단 시작' }))

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith('http://localhost:8080/api/dashboard/diagnosis/request', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          vehicleId: 'DIESEL-001',
          requestedBy: 'scenario-control',
          reason: 'manual-check',
        }),
        signal: expect.any(AbortSignal),
      })
    })

    expect(screen.getByText('진단 요청 완료')).toBeInTheDocument()
  })

  it('updates slider defaults when fault scenario and gear change', () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter initialEntries={['/scenario-control']}>
        <App />
      </MemoryRouter>,
    )

    fireEvent.click(screen.getByRole('button', { name: '냉각성능 저하 COOLING_DEGRADATION' }))
    expect(screen.getByLabelText('Throttle')).toHaveValue('35')
    expect(screen.getByLabelText('Brake')).toHaveValue('20')

    fireEvent.click(screen.getByRole('button', { name: 'P' }))
    expect(screen.getByLabelText('Throttle')).toHaveValue('0')
    expect(screen.getByLabelText('Brake')).toHaveValue('100')

    fireEvent.click(screen.getByRole('button', { name: 'D' }))
    expect(screen.getByLabelText('Throttle')).toHaveValue('35')
    expect(screen.getByLabelText('Brake')).toHaveValue('20')
  })
})
