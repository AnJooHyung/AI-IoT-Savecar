# Savecar

## 개요

Savecar는 AI-IoT 기반 차량 상태 예측정비 시스템이다. 현재 저장소는 실제 구현을 크게 늘리기 전에 팀 역할, 서비스 경계, API 계약, Backend 중심 작업 범위를 먼저 고정하는 문서 중심 단계다.

이 프로젝트에서 사용자 본인은 Backend 담당이며, Backend는 Java Spring Boot로 구현한다. `frontend`, `simulator`, `ai-server`의 실제 구현은 각각 담당 팀이 맡고, 본 저장소 문서는 그 협업 기준을 맞추기 위한 기준 문서 역할을 한다.

`frontend/`, `simulator/`, `ai-server/`는 외부 협업 코드 유입 영역이다. 현재는 로컬 문서 자리만 잡혀 있으며, 실제 구현은 팀원들의 별도 repository 또는 별도 작업물에서 `git clone`, `git pull`, `submodule`, 복사 방식 등으로 나중에 들어올 수 있다.

## 팀 역할

- 사용자 본인: `backend` 구현, Backend-WebSocket 연동, AI Server 연동, 외부 GPT API 연동 가능 범위 담당
- frontend/console 담당 팀: `dashboard`, `console` 구현 담당
- simulator/console 조작팀: `simulator`, `console` 담당
- AI 팀: `ai-server` 내부 AI 모델과 판정 로직 담당

## 아키텍처

- `dashboard`: 사용자용 실시간 차량 상태 및 진단 결과 화면
- `console`: 시나리오 시작/중지, throttle, brake, gear 조작 화면
- `backend`: Spring Boot 오케스트레이터, WebSocket push 서버, AI/GPT 통합 지점
- `simulator`: ECU/센서 데이터 합성, Track A/Track B 생성, console 조작 반영
- `ai-server`: `NORMAL/WATCH` 판정과 진단 근거 계산
- `외부 GPT API`: 체크리스트, 운전자 설명, 권장 조치, 예상 정비 비용, 최종 요약 생성

## 데이터 흐름

### Track A

- 목적: 실시간 기본 주행 상태 전달
- 주기: 1초
- 계약 이름: `VehicleTelemetry`
- 흐름: Simulator -> Backend -> dashboard WebSocket push
- 처리 원칙: Backend는 Track A를 DB에 저장하지 않는다.

### Track B 자동 수집형

- 목적: 주기적 진단용 ECU window 전달
- 주기: simulator 내부에서 1초 데이터 누적 후 10초 window 완성 시 전송
- 계약 이름: `EcuWindow`
- 흐름: simulator가 각 ECU별 1초 데이터를 10초간 모음 -> Backend 전송 -> AI Server 전달 -> `DiagnosisResult` 수신

### Track B 수동 진단형

- 목적: 사용자가 dashboard에서 직접 진단 실행
- 트리거: dashboard의 `진단` 버튼
- 계약 이름: `EcuWindow`
- 흐름: dashboard -> Backend 진단 요청 -> Backend가 simulator에 최근 10초 window 요청 -> simulator가 Backend에 `EcuWindow` 전달 -> AI Server 전달 -> `DiagnosisResult` 수신

Track A와 Track B는 목적, 생성 방식, 처리 경로를 섞지 않는다.

## Console 제어 흐름

- console 웹에서 시나리오 시작/중지, throttle, brake, gear 조작을 수행한다.
- console과 simulator는 같은 팀이 구현한다.
- console 조작 결과에 맞는 ECU 값은 simulator가 생성한다.
- simulator는 그 ECU 값들을 Backend에 전송한다.
- Backend는 수신 결과를 dashboard에 반영한다.

## AI 분리 원칙

### AI Server

- `NORMAL/WATCH` 판단
- 정상값 대비 오차 계산
- 임계점 초과 정도 계산
- 원인 후보와 `confidence`, `evidence` 반환

### 외부 GPT API

- 체크리스트 생성
- 운전자용 설명 생성
- 권장 조치 생성
- 예상 정비 비용 생성
- 최종 요약 생성

외부 GPT API는 `WATCH` 확정 이후에만 호출한다. GPT 응답은 반드시 JSON으로 파싱하고, 자유 텍스트 raw 응답을 그대로 dashboard에 전달하지 않는다.

## 상태 정책

- 허용 상태값: `NORMAL`, `WATCH`
- 금지 상태값: `RISK`, `CRITICAL`, `DANGER`
- GPT 호출 허용 시점: `WATCH` 확정 이후만 가능
- 초기 범위 제외 시나리오: DPF

## 서비스 책임 경계

- Backend는 Track A 수신, Track B 처리, dashboard WebSocket push, console 연계 입력 반영, AI/GPT 결과 통합을 담당한다.
- Backend는 `frontend`, `simulator`, `ai-server`의 실제 내부 구현을 직접 수정하지 않는다.
- Backend는 외부 팀 코드가 나중에 들어오는 전제로 interface, client, DTO를 계약 기반으로 설계한다.
- 실제 팀원 코드가 유입되면 Backend client는 실제 endpoint, path, payload에 맞춰 조정될 수 있어야 한다.
- frontend/console 담당 팀은 `dashboard`와 `console`을 구현한다.
- simulator/console 조작팀은 `simulator`를 구현한다.
- AI 팀은 `ai-server` 내부 모델과 진단 로직을 구현한다.

## 외부 협업 폴더 정책

- `frontend/`, `simulator/`, `ai-server/`는 외부 협업 산출물이 들어올 영역이다.
- Codex는 해당 폴더 안에 구현 파일을 만들거나 수정하지 않는다.
- 비어 있는 경우에만 `.gitkeep` 정도를 둘 수 있다.
- `README.md`나 API 계약 문서 수준의 수정만 허용한다.
- `package.json`, `pyproject.toml`, `src/` 같은 내부 구조는 팀원 코드가 들어오기 전까지 임의로 만들지 않는다.

## 초기 디렉터리 구조

```text
savecar/
├─ .codex/
│  └─ config.toml
├─ backend/
│  └─ README.md
├─ simulator/
│  └─ README.md
├─ ai-server/
│  └─ README.md
├─ frontend/
│  └─ README.md
├─ tests/
│  └─ README.md
├─ .env.example
├─ .gitignore
├─ AGENTS.md
└─ README.md
```

## 로컬 실행 순서

현재 단계는 문서 우선 기준 수립 단계이므로 아래 명령은 placeholder다. `frontend`, `simulator`, `ai-server`의 실제 실행 명령은 외부 협업 결과물이 유입된 뒤 실제화된다.

```powershell
# 1. 환경변수 준비
Copy-Item .env.example .env

# 2. Simulator / Console 준비
cd simulator
# python -m venv .venv
# pip install -r requirements.txt

# 3. AI Server 준비
cd ../ai-server
# python -m venv .venv
# pip install -r requirements.txt

# 4. Backend 준비
cd ../backend
# ./gradlew bootRun

# 5. Dashboard / Console 준비
cd ../frontend
# npm install
# npm run dev
```

## 테스트 전략 개요

- Backend는 Track A 비저장, Track A WebSocket push, Track B 자동/수동 진단 흐름, `WATCH` 이후 GPT 호출 제약을 검증한다.
- AI Server는 `DiagnosisResult` 계산과 `NORMAL | WATCH` 반환만 검증한다.
- simulator/console 팀은 조작 입력과 ECU 값 생성 흐름을 검증한다.
- dashboard 팀은 실시간 상태 표시와 수동 진단 트리거 UI를 검증한다.

## Local Integration Notes

- Simulator auto snapshot push target: `POST http://100.86.18.56:8080/api/diagnosis/track-b/auto`
- Compatibility endpoint still available: `POST http://100.86.18.56:8080/sensor/data`
- Scenario control apply action: `POST http://100.86.18.56:8000/control`
- Manual diagnosis request: `POST http://100.86.18.56:8080/api/diagnoses/manual`
- Dashboard websocket URL: `ws://100.86.18.56:8080/ws`
- Dashboard topics: `/topic/telemetry/light`, `/topic/diagnosis`
- Current local development default: backend local Python AI diagnosis + stub GPT

## 0528 수정사항

- `final_dataset.csv`는 정상 baseline으로 유지하고, simulator가 10초 ECU window를 만들 때 시나리오별 허용 센서만 이상치로 바꾼다.
- 배기/촉매 과열은 `EngineCoolantTemperature`, `EngineLoad`, `EngineRPM`, `Speed(OBD)`, `IntakeAirTemperature`, `TimingAdvance`, `TurboBoost`, `FuelFlowRate/Hour`만 변경한다.
- 냉각 성능 저하는 `EngineCoolantTemperature`, `EngineLoad`, `EngineRPM`, `Speed(OBD)`, `IntakeAirTemperature`, `Voltage`만 변경한다.
- DPF, EGR, ExhaustPressure 등 허용 목록 밖 센서는 과열/냉각 시나리오에서 건드리지 않도록 정리했다.
- simulator는 변경된 센서값을 `aiFeatures`에 담아 백엔드로 보내고, 백엔드는 main의 local Python AI 모델 연동으로 `WATCH` 원인을 과열 또는 냉각으로 판단한다.
- 테스트는 시나리오별 변경 센서 제한, 백엔드 전송 payload, 백엔드 진단 흐름이 깨지지 않는지 확인한다.
