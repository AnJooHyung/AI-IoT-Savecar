# Backend

## 역할
Spring Boot Backend는 Savecar의 중심 오케스트레이터다. Track A 실시간 수신, Track B snapshot 수신, dashboard WebSocket push, AI Server 연동, GPT 결과 통합을 담당한다.

## 책임과 비책임
- 책임
  - Simulator의 Track A `LightTelemetryRequest` 수신
  - Track A를 DB에 저장하지 않고 dashboard로 WebSocket push
  - simulator가 `POST /sensor/data`로 보내는 10초 snapshot 수신
  - simulator snapshot 원형 DTO를 보존하면서 AI Server 전달용 요청 DTO로 매핑
  - 매핑한 AI 요청 DTO를 AI Server로 전달
  - `DiagnosisResult` 수신
  - `WATCH`일 때만 GPT API 호출
  - AI 결과와 GPT JSON 결과를 통합해 dashboard로 WebSocket push
- 비책임
  - dashboard UI 구현
  - console UI 구현
  - simulator 내부 시나리오 생성 및 ECU 합성 로직
  - ai-server 내부 AI 모델 구현
  - `frontend/`, `simulator/`, `ai-server/` 외부 협업 폴더 내부 구현 생성 및 수정

## API 계약
현재 Backend DTO와 client는 계약 기반 skeleton이다. `frontend`, `simulator`, `ai-server` 팀 코드가 나중에 유입되면 실제 endpoint, path, payload에 맞춰 Backend 내부 client와 DTO 매핑을 조정할 수 있어야 한다.

simulator, AI Server, dashboard 연동은 강결합 구현이 아니라 교체 가능한 client/DTO 구조를 유지한다. 외부 GPT API 연동 구현은 Backend 범위이며 `backend/` 안에서 유지한다.

현재 scenario-control 프론트는 Backend가 아니라 simulator를 직접 호출한다. Backend는 현 시점에서 console relay를 핵심 경로로 사용하지 않고, simulator에서 push되는 Track B snapshot과 Track A 계약에 집중한다.

### Track A light telemetry 수신 계약
- 이름: `LightTelemetryRequest`
- 방향: Simulator -> Backend
- 주기: 1초
- 처리 원칙: DB 저장 없이 WebSocket push
- Endpoint: `POST /api/telemetry/light`
- 예시 필드
  - `vehicleId`
  - `speedKmh`
  - `rpm`
  - `gear`
- gear 허용값: `P`, `R`, `N`, `D`
- dashboard push payload 최소 필드: `speed`, `rpm`, `gear`
- WebSocket topic: `/topic/telemetry/light`

### Track B 자동 수집형 계약
- 이름: `SimulatorSnapshotRequest`
- 방향: Simulator -> Backend
- Endpoint: `POST /sensor/data`
- 생성 방식: simulator가 각 ECU별 1초 데이터를 10초간 누적 후 전송
- 예시 필드
  - `vehicleId`
  - `timestamp`
  - `source`
  - `scenarioId`
  - `scenarioLabel`
  - `scenarioActive`
  - `snapshotWindowSec`
  - `sampleIntervalSec`
  - `samples`

`samples` 내부에는 `driving`, `engineEcu`, `airIntakeEcu`, `exhaustEcu` 그룹이 포함된다.

### AI Server 요청/응답 계약
- 요청: `AiDiagnosisRequest`
- 응답: `DiagnosisResult`
- 응답 필드 최소 의미
  - `vehicleId`
  - `timestamp`
  - `status` (`NORMAL | WATCH`)
  - `anomalyScore`
  - `thresholdExcess`
  - `causeCandidates`
  - `confidence`
  - `evidence`

### GPT 후속 처리 계약
- 이름: `WatchGuidance`
- 생성 조건: `DiagnosisResult.status == WATCH`
- 호출 제약: `WATCH` 확정 이후에만 GPT API 호출
- 응답 처리 원칙: 반드시 JSON 파싱 후 구조화된 값만 사용
- 포함 항목 예시
  - `checklist`
  - `driverExplanation`
  - `recommendedActions`
  - `estimatedCost`
  - `finalSummary`

### Dashboard push 계약
- 목적: dashboard에 실시간 상태와 진단 결과를 WebSocket으로 전달
- WebSocket endpoint: `/ws`
- telemetry topic: `/topic/telemetry/light`
- diagnosis topic: `/topic/diagnosis`
- telemetry payload 최소 필드
  - `speed`
  - `rpm`
  - `gear`
- diagnosis payload 필드
  - `status`
  - `title`
  - `anomalyProbability`
  - `message`
  - `evidence`
  - `causes`
  - `checklist`
  - `solution`

### Console 조작 반영 계약
- 현재 구조: scenario-control 프론트가 `POST http://localhost:8000/control`로 simulator를 직접 호출한다.
- Backend 역할: simulator 상태 조회용 client 계약 유지, 향후 relay 구조 전환 시 Backend 내부에서만 조정 가능하게 설계

## 저장 범위
- Track A는 저장하지 않는다.
- Track B, `DiagnosisResult`, `WatchGuidance`의 저장 여부는 이번 단계에서 미정이다.

## 패키지 구조
- `config`: WebSocket, WebClient, scheduling 설정
- `common`: 공통 enum과 경로 상수
- `telemetry`: `LightTelemetryRequest`, `LightTelemetryMessage`, controller, validation, broadcast service
- `simulator`: simulator snapshot DTO, 상태 조회 client, 향후 relay용 계약
- `diagnosis`: AI 요청 DTO, snapshot mapper, AI Server 호출 구조와 진단 orchestration
- `gpt`: WATCH 후속 GPT 연동 구조와 DTO
- `websocket`: dashboard push DTO와 STOMP broadcast service
- `history`: Track B 진단 이력용 JPA skeleton

이 구조는 외부 협업 팀의 실제 구현이 들어와도 Backend 내부만 수정해 연동점을 맞출 수 있도록 분리한 것이다.

## 외부 연동 기준
- scenario-control 프론트는 현재 `POST http://localhost:8000/control`로 simulator를 직접 호출한다.
- simulator는 현재 `POST http://localhost:8080/sensor/data`로 Track B snapshot을 Backend에 전달한다.
- `final_dataset.csv`는 simulator가 정상 주행 기준 데이터로 사용하는 source이며, Backend는 이 데이터에서 파생된 snapshot 신호 의미를 보존하도록 DTO와 매핑을 유지한다.

## 실행 명령
현재 단계는 문서 우선 정리 단계다. 아래 명령은 placeholder다.

```powershell
cd backend
.\gradlew.bat bootRun
```

## 테스트 전략
- Track A 수신 데이터가 DB에 저장되지 않는지 검증한다.
- Track A가 dashboard WebSocket으로 정상 push되는지 검증한다.
- Track A endpoint가 `POST /api/telemetry/light`에서 validation을 수행하는지 검증한다.
- gear가 `P`, `R`, `N`, `D` 외 값이면 거부되는지 검증한다.
- `POST /sensor/data` snapshot payload가 validation되는지 검증한다.
- snapshot 수신 시 diagnosis orchestration이 호출되는지 검증한다.
- `NORMAL` snapshot도 diagnosis topic payload로 변환되는지 검증한다.
- `NORMAL`일 때 GPT API가 호출되지 않는지 검증한다.
- `WATCH`일 때만 GPT API가 호출되는지 검증한다.
- GPT JSON parse 성공/실패 처리 분기를 검증한다.

## 테스트 명령
```powershell
cd backend
.\gradlew.bat test
```
## Local Dev Default Mode

- `savecar.diagnosis.mode=stub`
- `savecar.gpt.mode=stub`
- Native websocket endpoint: `/ws`
- Optional SockJS compatibility endpoint: `/ws-sockjs`
- Dashboard websocket URL: `ws://localhost:8080/ws`
