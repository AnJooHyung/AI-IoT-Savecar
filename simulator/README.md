# Simulator

## 역할

Python simulator는 디젤차 프로젝트의 정상 주행 baseline CSV에서 1초 센서 샘플을 뽑고, `faultScenarioId`별 이상 패턴을 일부 센서에만 덧씌운 뒤 Track A / Track B 데이터를 만든다.

중요한 점:

- `final_dataset (1).csv`는 backend 최종 입력이 아니다.
- 이 CSV는 simulator가 정상 센서값을 샘플링하는 baseline이다.
- Track B backend 전송은 기존 legacy averaged payload를 유지한다.
- 내부 Track B snapshot은 `samples` 배열을 유지한다.

## 사용하는 데이터셋

- 기본 경로: `/Users/youbin/Desktop/car/final_dataset (1).csv`
- fallback: `final_dataset.csv`

새 CSV에서 직접 사용하는 컬럼:

- 기본 주행/Track A
  - `Speed(OBD)(KM/h)`
  - `EngineRPM(RPM)`
  - `EngineLoad(%)`
  - `ThrottlePosition(Manifold)(%)`
  - `Voltage(OBDAdapter)(V)`
- 엔진/냉각
  - `EngineCoolantTemperature(°C)`
  - `IntakeAirTemperature(°C)`
- 연료
  - `FuelFlowRate/Hour(l/hr)`
  - `FuelFlowRate/Minute(cc/min)`
  - `FuelTrimBank1LongTerm(%)`
  - `FuelTrimBank1ShortTerm(%)`
- 흡기/출력
  - `IntakeManifoldPressure(psi)`
  - `TurboBoost&VacuumGauge(psi)`
  - `EngineKW(AtTheWheels)(KW)`
  - `Horsepower(AtTheWheels)(hp)`
- 진동
  - `G(x)`
  - `G(y)`
  - `G(z)`
  - `AccelerationSensor(Total)(g)`

backend 호환용으로 simulator 내부에서 계속 파생하는 필드:

- `massAirFlowRate`
- `egrCommanded`
- `egrError`
- `exhaustPressureBank1`
- `dpfBank1DeltaPressure`
- `dpfBank1InletTemperature`
- `acceleratorPedalPositionD`

## 지원하는 faultScenarioId

canonical scenario:

- `NORMAL`: 정상 주행
- `COOLANT_LEAK_OVERHEAT`: 냉각수 누수/엔진 과열 의심
- `BELT_SLIP_VOLTAGE_UNSTABLE`: 벨트 슬립/전압 불안정 의심
- `FUEL_SYSTEM_RICH`: 연료 과분사/연소 이상 의심
- `EXHAUST_INCOMPLETE_COMBUSTION`: 배기 냄새/불완전연소 의심
- `DIESEL_SMOKE_AIR_INTAKE`: 매연 증가/흡기 이상 의심
- `BURNING_RUBBER_BELT`: 고무 타는 냄새/벨트 마찰 의심

legacy 입력도 계속 허용:

- `DPF_BLOCKAGE` -> `DIESEL_SMOKE_AIR_INTAKE`
- `EXHAUST_CATALYST_OVERHEAT` -> `EXHAUST_INCOMPLETE_COMBUSTION`
- `COOLING_DEGRADATION` -> `COOLANT_LEAK_OVERHEAT`

## 시나리오별 조작 feature

- `NORMAL`
  - baseline CSV 값을 그대로 사용
- `COOLANT_LEAK_OVERHEAT`
  - `EngineCoolantTemperature(°C)` 점진 상승
  - `IntakeAirTemperature(°C)` 소폭 상승
- `BELT_SLIP_VOLTAGE_UNSTABLE`
  - `Voltage(OBDAdapter)(V)`를 11V~12.6V대로 흔듦
  - `G(x)`, `G(y)`, `AccelerationSensor(Total)(g)`에 경미한 진동 추가
- `FUEL_SYSTEM_RICH`
  - `FuelFlowRate/Hour(l/hr)`
  - `FuelFlowRate/Minute(cc/min)`
  - `FuelTrimBank1ShortTerm(%)`
  - `FuelTrimBank1LongTerm(%)`
- `EXHAUST_INCOMPLETE_COMBUSTION`
  - `FuelTrimBank1ShortTerm(%)`
  - `EngineLoad(%)`
  - `EngineKW(AtTheWheels)(KW)`
  - `Horsepower(AtTheWheels)(hp)`
- `DIESEL_SMOKE_AIR_INTAKE`
  - `EngineLoad(%)`
  - `FuelFlowRate/Hour(l/hr)`
  - `FuelFlowRate/Minute(cc/min)`
  - `IntakeManifoldPressure(psi)`
  - `TurboBoost&VacuumGauge(psi)`
  - `EngineKW(AtTheWheels)(KW)`
  - `Horsepower(AtTheWheels)(hp)`
- `BURNING_RUBBER_BELT`
  - `Voltage(OBDAdapter)(V)`
  - `G(x)`, `G(y)`, `G(z)`
  - `AccelerationSensor(Total)(g)`
  - `EngineCoolantTemperature(°C)` 소폭 상승

## Track A / Track B

- Track A
  - 목적: dashboard 실시간 계기판
  - 전송 주기: 1초
  - 필드: `speedKmh`, `rpm`, `gear`
  - backend endpoint: `/api/telemetry/light`
- Track B
  - 목적: 10초 샘플 window 기반 자동 진단
  - 내부 구조: `samples` 배열 유지
  - backend 전송: 기존 `/api/diagnosis/track-b/auto` legacy averaged payload 유지
  - 호환을 위해 `ecuSignals` / `nodeSignals` 필드명은 유지

## D / P sample_buffer 정책

- `D`
  - 1초마다 sample 생성
  - `sample_buffer`에 append
  - 10개가 모이면 internal Track B snapshot 생성
  - 이후 legacy Track B payload로 backend POST
- `P`
  - `sample_buffer.clear()`
  - Track B 생성 금지
  - driving-state는 `speed=0`, `rpm=850`, `gear=P`

## 실행

```bash
uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

Optional backend target:

```bash
BACKEND_BASE_URL=http://127.0.0.1:8080 uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

## 확인용 API

- `GET /health`
- `GET /control/latest`
- `GET /simulator/driving-state`
- `GET /simulator/buffer-status`
