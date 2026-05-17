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
