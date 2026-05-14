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
