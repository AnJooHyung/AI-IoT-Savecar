# Simulator

## 역할

Python simulator는 정상 주행 기준 데이터와 fault scenario를 사용해 1초 센서 sample과 10초 진단 window를 만든다.

현재 책임:

- `POST /control`로 최신 제어 상태 유지
- 1초 Track A light telemetry 생성
- 10초 averaged legacy Track B window 생성
- backend `/api/diagnosis/track-b/auto` 전송
- 마지막으로 완성된 유효 주행 10초 window 보관

## 주요 API

- `GET /health`
- `POST /control`
- `GET /control/latest`
- `GET /simulator/driving-state`
- `GET /simulator/buffer-status`
- `GET /simulator/diagnosis-window/latest`

## 마지막 유효 주행 window

수동 진단을 위해 simulator는 자동 10초 진단을 보낼 때 마지막 완성 window를 메모리에 함께 보관한다.

- `P`로 들어가면 현재 진행 중 `sample_buffer`는 비운다.
- 하지만 이미 완성된 마지막 유효 주행 window는 유지한다.
- backend는 `GET /simulator/diagnosis-window/latest`를 통해 이 window를 읽어 `P` 상태 수동 진단에 재사용한다.

## 실행

```bash
uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

Optional backend target:

```bash
BACKEND_SENSOR_DATA_URL=http://100.86.18.56:8080/api/diagnosis/track-b/auto BACKEND_LIGHT_TELEMETRY_URL=http://100.86.18.56:8080/api/telemetry/light uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```
