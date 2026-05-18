# SaveCar

SaveCar는 디젤차 이상 상황 데모를 위한 차량 시뮬레이션 프로젝트다. 현재 저장소에는 기존 `backend` 뼈대와 함께, 시나리오 웹과 가상 ECU 시뮬레이터 구현이 포함되어 있다.

## 이번 브랜치에서 추가된 핵심

### 시나리오 웹

- 경로: `frontend/scenario-control`
- 역할: 운전자가 시나리오, 기어, throttle, brake를 선택해서 시뮬레이터 `POST /control`로 전송
- 특징:
  - `NORMAL`, `SMELL_EXHAUST`, `SMELL_BURNING`, `SMELL_FUEL` 지원
  - 시나리오/기어 선택에 따라 throttle, brake 자동 보정
  - 전송 payload 미리보기 제공

### 시뮬레이터 / 가상 HPC

- 경로: `simulator`
- 역할: `final_dataset.csv`를 정상 기준 데이터로 읽고, 시나리오에 맞는 센서 sample 생성
- 특징:
  - `GET /control/latest`
  - `GET /simulator/driving-state`
  - `GET /simulator/buffer-status`
  - `scenarioActive=true` 동안 1초마다 sample 생성
  - 10초마다 `samples[]` snapshot 생성 후 `/sensor/data`로 반복 전송
  - 전송 실패 시에도 중단되지 않고 다음 주기 계속 동작

## 현재 구현된 범위

- 시나리오 웹에서 시뮬레이터 control 전송
- dataset 기반 row 선택
- 시나리오별 센서 효과 적용
- driving-state 응답
- 1초 sample 생성
- 10초 snapshot 버퍼링
- backend `/sensor/data` 전송
- 전송 성공/실패 로그 및 buffer 상태 확인

## 아직 포함하지 않은 범위

- Spring Boot 저장 로직
- DB 저장
- `status`, `riskScore`, `faultProbability` 계산
- 진단 결과 생성
- GPT/LLM 진단 생성

## 실행 방법

### 시뮬레이터 실행

```bash
cd /Users/youbin/Desktop/car
python3 -m uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

백엔드 전송 URL 변경:

```bash
BACKEND_SENSOR_DATA_URL=http://localhost:8080/sensor/data python3 -m uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

### 시나리오 웹 실행

```bash
cd /Users/youbin/Desktop/car/frontend/scenario-control
npm install
npm run dev
```

브라우저:

```text
http://localhost:3000/scenario-control
```

## 주요 API

- `POST /control`
- `GET /control/latest`
- `GET /simulator/driving-state`
- `GET /simulator/buffer-status`
- `GET /health`

## 검증

프론트:

```bash
cd /Users/youbin/Desktop/car/frontend/scenario-control
npm test -- --run
npm run build
```

시뮬레이터:

```bash
cd /Users/youbin/Desktop/car
python3 -m pytest simulator/tests/test_api.py simulator/tests/test_dataset_loader.py simulator/tests/test_scenario_effects.py simulator/tests/test_snapshot_buffer.py simulator/tests/test_buffer_status_api.py -q
```

<<<<<<< HEAD
## 현재 실행 기준

현재 저장소 기준으로 시스템 흐름은 아래와 같다.

1. `frontend/scenario-control`에서 시나리오, 기어, throttle, brake를 선택한다.
2. 시나리오 웹은 `POST http://localhost:8000/control`로 simulator를 직접 호출한다.
3. simulator는 제어 상태를 반영하고 1초마다 sample을 누적한다.
4. `scenarioActive=true` 상태에서는 10초마다 snapshot을 만들어 `POST http://localhost:8080/sensor/data`로 backend에 전송한다.
5. backend는 snapshot을 수신해 validation 후 AI 진단 요청용 DTO로 매핑한다.
6. dashboard 웹은 SockJS/STOMP로 backend `/ws`에 연결하고 `/topic/telemetry/light`, `/topic/diagnosis`를 구독한다.

## 현재 바로 되는 것

- `scenario-control -> simulator` 제어 전송
- simulator의 1초 sample 생성과 10초 snapshot 전송
- backend의 `/sensor/data` 수신과 DTO validation
- backend의 dashboard WebSocket topic 제공

## 아직 미완성인 부분

- `WebClientDiagnosisClient` 실제 AI Server 호출 로직
- simulator의 Track A 1초 push 구현
- backend의 real diagnosis 결과 생성
- backend의 GPT/LLM 실제 연동 결과 생성

즉, 현재는 연동 배선과 계약은 맞춰진 상태이지만, AI 진단과 Track A 실시간 push는 아직 완성 전이다.

## 통합 실행 방법

### 1. Backend 실행

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat bootRun
```

기본 포트:

```text
http://localhost:8080
```

### 2. Simulator 실행

```powershell
cd C:\Capstone\savecar
python -m pip install -r simulator\requirements.txt
python -m uvicorn simulator.app:app --reload --port 8000
```

backend snapshot 전송 endpoint는 기본적으로 아래를 사용한다.

```text
http://localhost:8080/sensor/data
```

### 3. Scenario Control 실행

```powershell
cd C:\Capstone\savecar\frontend\scenario-control
npm install
npm run dev
```

브라우저:

```text
http://localhost:3000/scenario-control
```

### 4. Dashboard 실행

```powershell
cd C:\Capstone\savecar\frontend\dashboard\save-car-front
npm install
$env:VITE_USE_MOCK="false"
$env:VITE_WS_URL="http://localhost:8080/ws"
npm run dev
```

브라우저:

```text
http://localhost:5173
```

## dashboard에서 기대할 수 있는 결과

- backend WebSocket이 정상 연결되면 dashboard는 `/topic/telemetry/light`, `/topic/diagnosis`를 구독한다.
- 현재 simulator에는 Track A 1초 push가 아직 없어서 speed/rpm/gear가 자동 실시간 반영되지는 않을 수 있다.
- 현재 AI client도 skeleton 상태라 real diagnosis 결과는 아직 완전하게 표시되지 않을 수 있다.
- 따라서 지금 단계에서는 scenario-control과 simulator 로그, backend snapshot 수신까지가 주된 확인 포인트다.

## 다음 구현 우선순위

1. `WebClientDiagnosisClient`를 실제 AI Server 계약에 맞게 구현
2. simulator의 Track A 1초 push 또는 backend polling 방식 확정
3. `WATCH`일 때만 GPT JSON 응답을 조합해 `/topic/diagnosis`로 push
## Local Dev Defaults

- Backend default diagnosis mode: `stub`
- Backend default GPT mode: `stub`
- Dashboard websocket URL: `ws://localhost:8080/ws`
- Simulator snapshot endpoint: `POST http://localhost:8080/sensor/data`

```cmd
set VITE_USE_MOCK=false
set VITE_WS_URL=ws://localhost:8080/ws
```
=======
## [0515 수정사항]

### 프론트 대시보드 추가

- `frontend/dashboard` 경로에 운전자 대시보드 프론트 추가
- Vite dev server를 `5173` 포트로 고정
- mock 비교 구조는 유지하고, 기본 실행은 실제 backend 연결 기준으로 정리

### 대시보드 연결 계층 정리

- 환경변수
  - `VITE_BACKEND_BASE_URL`
  - `VITE_SIMULATOR_BASE_URL`
  - `VITE_VEHICLE_ID`
  - `VITE_USE_MOCK`
  - `VITE_WS_URL`
- backend STOMP 연결 기준 반영
  - WebSocket endpoint: `/ws/dashboard`
  - telemetry topic: `/topic/telemetry/light`
  - diagnosis topic: `/topic/dashboard`
- 수동 진단 요청 API 연결
  - `POST /api/dashboard/diagnosis/request`

### 시나리오 웹 정리

- 상단 제목 문구를 `시나리오 생성`으로 정리
- 관련 테스트 문구도 함께 갱신

### 현재 확인 상태

- `frontend/dashboard`
  - `npm test` 통과
  - `npm run build` 통과
  - `npm run dev` 및 `http://localhost:5173` 접속 확인
- `backend`
  - `POST /api/telemetry/light`는 `202 Accepted` 확인
  - `POST /api/dashboard/diagnosis/request`는 아직 skeleton 상태로 `500` 발생

### 주의

- 이번 반영에는 backend 소스 수정이 포함되지 않음
- dashboard 계기값 반영은 simulator가 backend `POST /api/telemetry/light` 계약에 맞게 보내도록 추가 정리가 필요함

## [0516 수정사항]

### 시나리오 웹

- 고장 시나리오 선택을 아래 4개로 정리
  - `NORMAL`: 정상 주행
  - `DPF_BLOCKAGE`: DPF 막힘
  - `EXHAUST_CATALYST_OVERHEAT`: 배기/촉매 과열
  - `COOLING_DEGRADATION`: 냉각성능 저하
- 화면에서는 새 `faultScenarioId`를 기준으로 선택하고, 기존 시뮬레이터 호환을 위해 `scenarioId`도 같이 전송하도록 유지
  - `NORMAL` -> `NORMAL`
  - `DPF_BLOCKAGE` -> `SMELL_EXHAUST`
  - `EXHAUST_CATALYST_OVERHEAT` -> `SMELL_BURNING`
  - `COOLING_DEGRADATION` -> `SMELL_BURNING`
- 운전자 체감 이상 선택은 고장 시나리오와 별도로 유지
  - `EXHAUST_SMELL`: 매캐한 배기가스 냄새
  - `BURNING_SMELL`: 타는 냄새
  - `VIBRATION`: 진동 느낌
  - `NOISE`: 소음
  - `POOR_ACCELERATION`: 차가 잘 안감
- `센서 기반 자동 감지`
  - `triggerMode= AUTO_DETECT`
  - `autoDetectEnabled= true`
  - 센서 흐름을 기준으로 시스템이 이상 징후를 먼저 감지하는 모드
- `운전자 직접 진단 요청`
  - `triggerMode= MANUAL_REQUEST`
  - `autoDetectEnabled= false`
  - 운전자가 이상을 체감한 뒤 직접 진단을 요청하는 모드
- 버튼 의미도 정리
  - `시나리오 적용`: 현재 선택한 시나리오, 증상, 기어, throttle, brake를 시뮬레이터 현재 상태로 반영
  - `진단 시작`: 현재 구현에서는 같은 `/control` 전송을 사용하지만, 발표 흐름상 “이 상태로 진단을 시작한다”는 의미의 버튼
  - 즉 현재는 둘 다 제어 JSON을 보내지만, 의미상 `시나리오 적용`은 상태 반영, `진단 시작`은 진단 흐름 시작으로 구분
- 시나리오 웹에서 시뮬레이터로 보내는 제어 JSON 구조는 아래 필드를 유지
  - `vehicleId`
  - `gear`
  - `faultScenarioId`
  - `symptoms`
  - `triggerMode`
  - `autoDetectEnabled`
  - `throttle`
  - `brake`

### 시뮬레이터

- `POST /control`에서 시나리오 웹 제어 JSON을 그대로 수신하도록 확장
  - `vehicleId`
  - `gear`
  - `faultScenarioId`
  - `symptoms`
  - `triggerMode`
  - `autoDetectEnabled`
  - `throttle`
  - `brake`
  - 기존 호환 필드인 `scenarioId`, `scenarioLabel`, `scenarioActive`도 내부에서 같이 유지
- `final_dataset.csv`를 정상 주행 기준 데이터셋으로 사용해 1초마다 센서 샘플 생성
  - 직접 사용 컬럼
    - `EngineRPM(RPM)`
    - `Speed(OBD)(KM/h)`
    - `EngineLoad(%)`
    - `EngineCoolantTemperature(°C)`
    - `IntakeAirTemperature(°C)`
    - `FuelFlowRate/Hour(l/hr)`
    - `ThrottlePosition(Manifold)(%)`
    - `IntakeManifoldPressure(psi)`
  - 내부 파생 센서
    - `massAirFlowRate`
    - `egrCommanded`
    - `egrError`
    - `exhaustPressureBank1`
    - `dpfBank1DeltaPressure`
    - `dpfBank1InletTemperature`
    - `acceleratorPedalPositionD`
- 시나리오별 센서 조작 기준을 Watch/Warning 수준으로 정리
  - `NORMAL`
    - 정상 데이터셋 값을 거의 그대로 사용
    - throttle, brake에 따라 `speedObd`, `engineRpm`, `engineLoad`만 자연스럽게 보정
  - `DPF_BLOCKAGE`
    - `dpfBank1DeltaPressure` 약 `+2.5 ~ +5.0`
    - `exhaustPressureBank1` 약 `+1.5 ~ +3.5`
    - `dpfBank1InletTemperature` 약 `+40 ~ +90`
    - `engineLoad` 약 `+10 ~ +20`
    - `egrError` 약 `+5 ~ +12`
  - `EXHAUST_CATALYST_OVERHEAT`
    - `dpfBank1InletTemperature` 약 `+120 ~ +220`
    - `exhaustPressureBank1` 약 `+0.8 ~ +2.0`
    - `engineLoad` 약 `+10 ~ +25`
    - `fuelFlowRatePerHour` 약 `+1.5 ~ +4.0`
    - `engineCoolantTemperature` 약 `+3 ~ +8`
  - `COOLING_DEGRADATION`
    - `engineCoolantTemperature` 약 `+10 ~ +22`
    - `engineLoad` 약 `+10 ~ +20`
    - `fuelFlowRatePerHour` 약 `+1.0 ~ +3.0`
    - `intakeAirTemperature` 약 `+3 ~ +7`
    - `dpfBank1DeltaPressure`는 정상 또는 `+0.5` 이하만 증가
- 샘플 생성 및 전송 흐름
  - `D/R/N` 기어에서는 1초마다 센서 샘플 생성
  - 샘플 10개를 모아 10초 window로 구성
  - backend `/api/diagnosis/track-b/auto`로 전송
  - 현재 backend 실제 계약에 맞춰 `samples[]` 전체 대신 window 평균 ECU 신호와 최신 주행 신호를 압축 전송
- `P` 기어에서는 샘플 생성과 backend 전송을 중지하도록 유지
  - 상태 로그: `reason=gear_P`

### 검증

- `frontend/scenario-control`
  - `npm test` 통과
  - `npm run build` 통과
- `simulator`
  - `python3 -m pytest simulator/tests -q` 통과
  - `POST /control`로 4개 시나리오 제어 수신 확인
  - 1초 샘플 생성 및 10초 window 전송 시도 로그 확인
  - `P` 기어에서 버퍼링/전송 중지 확인
>>>>>>> 9b8be0da50b19d611edb93f3566a073a2415fa33
