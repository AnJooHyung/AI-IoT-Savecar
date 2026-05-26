# Simulator

## 역할

Python Simulator는 디젤차 이상 상황 데모를 위해 정상 주행 기준 데이터에서 ECU/센서 sample을 만들고, 시나리오 효과를 입혀 backend로 전달하는 가상 HPC 역할을 한다.

## 현재 책임

- `POST /control`로 받은 최신 운전 상태 유지
- `faultScenarioId` 우선 기준으로 시나리오 제어
- `final_dataset.csv` 기반 정상 row 선택
- 시나리오별 센서 효과 적용
- `GET /simulator/driving-state` 제공
- 1초 sample 생성
- 10초 window 버퍼링
- backend `/api/diagnosis/track-b/auto` 반복 전송

## 현재 하지 않는 일

- 최종 상태 판정
- `riskScore`, `faultProbability` 계산
- GPT/LLM 호출
- 프론트 렌더링용 진단 데이터 생성

## 실행

```bash
uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

Optional backend target:

```bash
BACKEND_SENSOR_DATA_URL=http://100.86.18.56:8080/api/diagnosis/track-b/auto BACKEND_LIGHT_TELEMETRY_URL=http://100.86.18.56:8080/api/telemetry/light uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

## 확인용 API

- `GET /health`
- `GET /control/latest`
- `GET /simulator/driving-state`
- `GET /simulator/buffer-status`

## 샘플링 동작

- `P` gear only sampling paused
- 1 second sample interval
- 10 sample snapshot window
- repeated backend send for `R/N/D`
- send failures are logged and do not stop the simulator

## 지원하는 faultScenarioId

- `NORMAL`
- `DPF_BLOCKAGE`
- `EXHAUST_CATALYST_OVERHEAT`
- `COOLING_DEGRADATION`

## CSV mapping confirmed from `final_dataset.csv`

- Used directly:
  - `EngineRPM(RPM)`
  - `Speed(OBD)(KM/h)`
  - `EngineLoad(%)`
  - `EngineCoolantTemperature(°C)`
  - `IntakeAirTemperature(°C)`
  - `FuelFlowRate/Hour(l/hr)`
  - `ThrottlePosition(Manifold)(%)`
  - `IntakeManifoldPressure(psi)`
- Missing in CSV, derived internally for simulator-only sensor generation:
  - `EGRCommanded(%)`
  - `EGRError(%)`
  - `ExhaustPressureBank1(psi)`
  - `DPFBank1DeltaPressure(psi)`
  - `DPFBank1InletTemperature(°C)`
  - `MassAirFlowRate`
  - `AcceleratorPedalPositionD(%)`
