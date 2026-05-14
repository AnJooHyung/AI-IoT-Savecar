# SaveCar

디젤차 이상 상황 데모를 위한 시나리오 웹 + 가상 ECU 시뮬레이터 구현본입니다.

## 포함 범위

- 시나리오 웹
  - 경로: `frontend/scenario-control`
  - 역할: 시나리오, 기어, throttle, brake를 선택해서 시뮬레이터로 `POST /control` 전송
  - 특징: 시나리오/기어 선택에 따라 throttle, brake가 자동 보정됨

- 시뮬레이터 / 가상 HPC
  - 경로: `simulator`
  - 역할: `final_dataset.csv`를 정상 기준 데이터로 읽고, 시나리오에 맞는 센서값 생성
  - 특징: `scenarioActive=true` 동안 1초마다 sample 생성, 10초마다 `samples[]`를 백엔드 `/sensor/data`로 전송

## 현재 구현된 핵심 기능

- `POST /control`
- `GET /control/latest`
- `GET /simulator/driving-state`
- `GET /simulator/buffer-status`
- `final_dataset.csv` 기반 row 선택
- `NORMAL`, `SMELL_EXHAUST`, `SMELL_BURNING`, `SMELL_FUEL` 시나리오 효과 적용
- 1초 sample 생성
- 10초 snapshot 버퍼링
- 백엔드 전송 성공/실패 로그 처리

## 아직 포함하지 않은 범위

- Spring Boot 저장 로직
- DB 저장
- `status`, `riskScore`, `faultProbability` 계산
- 진단 결과 생성
- GPT/LLM 진단 생성

## 실행 방법

### 1. 시뮬레이터 실행

```bash
cd /Users/youbin/Desktop/car
python3 -m uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

백엔드 수신 URL을 바꾸려면:

```bash
BACKEND_SENSOR_DATA_URL=http://localhost:8080/sensor/data python3 -m uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

### 2. 시나리오 웹 실행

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
```

시뮬레이터:

```bash
cd /Users/youbin/Desktop/car
python3 -m pytest simulator/tests/test_api.py simulator/tests/test_dataset_loader.py simulator/tests/test_scenario_effects.py simulator/tests/test_snapshot_buffer.py simulator/tests/test_buffer_status_api.py -q
```
