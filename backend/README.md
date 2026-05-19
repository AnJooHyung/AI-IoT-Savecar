# Backend

## 개요

이 backend는 Savecar에서 중간 오케스트레이터 역할을 한다.

- simulator가 보내는 Track A / Track B 데이터를 받는다.
- Track A는 저장하지 않고 dashboard로 바로 websocket push 한다.
- Track B는 자동 진단과 수동 진단 두 흐름으로 처리한다.
- 현재는 `ai-server`와 외부 GPT가 아직 완성되지 않았다고 가정하고, 기본 동작은 `stub diagnosis + stub GPT` 모드로 맞춰져 있다.

즉, 현재 backend는 “실제 외부 AI가 없어도 전체 연동 흐름이 끊기지 않게 만들어 둔 통합 허브”라고 보면 된다.

---

## 현재 전체 흐름

### 1. 시나리오 적용

조작 console에서 `시나리오 적용` 버튼을 누르면 frontend scenario-control이 simulator의 `/control`로 요청을 보낸다.

흐름:

`scenario-control -> POST http://localhost:8000/control -> simulator`

이 요청에는 아래 정보가 들어간다.

- `faultScenarioId`
- `symptoms`
- `triggerMode`
- `gear`
- `throttle`
- `brake`
- `scenarioId`
- `scenarioLabel`
- `scenarioActive`

simulator는 이 값을 받아 내부 상태를 바꾸고, 이후 1초마다 생성하는 샘플과 10초 Track B window 생성 방식에 반영한다.

즉, `시나리오 적용`은 **진단을 실행하는 버튼이 아니라 simulator의 상태를 바꾸는 버튼**이다.

---

### 2. Track A 흐름

Track A는 실시간 기본 주행값이다.

의도된 흐름:

`simulator -> POST /api/telemetry/light -> backend -> /topic/telemetry/light`

현재 backend 동작:

- endpoint: `POST /api/telemetry/light`
- request DTO: `LightTelemetryRequest`
- push topic: `/topic/telemetry/light`
- 저장: 하지 않음

즉, Track A는 dashboard에 속도, rpm, gear 같은 기본 주행 상태를 실시간으로 보여 주기 위한 흐름이다.

---

### 3. Track B 자동 진단 흐름

Track B 자동 진단은 simulator가 1초 샘플을 10초 동안 모은 뒤 backend에 자동 전송하는 흐름이다.

현재 실제 흐름:

`simulator -> POST /api/diagnosis/track-b/auto -> backend -> diagnosis -> /topic/diagnosis`

현재 simulator는 10초치 샘플 전체를 그대로 보내지 않고, 평균낸 ECU 값과 최신 주행값을 묶은 legacy payload를 보낸다.

현재 backend는 두 형식을 모두 받을 수 있다.

- `POST /api/diagnosis/track-b/auto`
- `POST /sensor/data` 호환 유지

backend는 payload 형태를 보고 아래 중 하나로 분기한다.

- `SimulatorSnapshotRequest`: newer samples 기반 형식
- `LegacyTrackBRequest`: 현재 simulator가 보내는 평균값 기반 형식

즉, `센서 기반 자동 감지`는 **사용자가 버튼을 누르지 않아도 simulator가 10초 단위로 자동 진단 입력을 backend로 보내는 방식**이다.

---

### 4. Track B 수동 진단 흐름

수동 진단은 사용자가 `진단 시작` 버튼을 눌렀을 때 수행된다.

현재 실제 흐름:

`scenario-control -> POST /api/dashboard/diagnosis/request -> backend`

endpoint:

- `POST /api/dashboard/diagnosis/request`

request DTO:

- `ManualDiagnosisRequest`

현재 구현상 이 요청은 simulator에 “최근 10초 버퍼를 달라”라고 다시 요청하지 않는다.

대신 backend가 simulator에서 아래 상태를 조회해서 즉시 진단을 만든다.

- `/control/latest`
- `/simulator/driving-state`
- 필요 시 `/simulator/buffer-status`

즉, 현재 `진단 시작`은 **simulator 상태를 변경하는 버튼이 아니라, 지금 상태 기준으로 즉시 diagnosis를 만들어 dashboard로 보내는 트리거**다.

---

## 질문 3개에 대한 코드 기준 설명

### 1. 진단 시작 방식이 왜 2가지인가

코드 기준으로 두 방식의 차이는 “누가 진단을 시작시키는가”다.

#### 센서 기반 자동 감지

- simulator가 주체다.
- simulator는 1초 샘플을 내부 buffer에 쌓는다.
- 10초가 되면 자동으로 backend에 Track B payload를 전송한다.
- backend는 이를 받아 diagnosis를 수행하고 dashboard로 push 한다.

즉, **조건이 쌓이면 시스템이 스스로 진단하는 방식**이다.

#### 운전자 직접 진단 요청

- 사용자가 주체다.
- 사용자가 버튼을 눌러 backend 수동 진단 endpoint를 호출한다.
- backend는 현재 simulator 상태를 읽어 즉시 diagnosis를 만든다.

즉, **사용자가 지금 당장 평가해 달라고 요청하는 방식**이다.

#### 왜 둘 다 필요하냐

설계 의도는 다르다.

- 자동 감지: 사용자가 아무것도 안 해도 이상 징후를 시스템이 감지
- 수동 요청: 사용자가 이상을 느꼈을 때 즉시 점검

현재는 둘 다 결국 backend diagnosis로 이어져서 체감상 비슷해 보일 수 있다.  
하지만 트리거 주체와 타이밍이 다르다.

---

### 2. 고장 시나리오 선택과 운전자 체감 이상이 왜 분리되어 있나

이 둘은 의미가 다르다.

#### 고장 시나리오 선택

이 값은 simulator 내부 센서/ECU 합성 규칙을 바꾼다.

예:

- `DPF_BLOCKAGE`
- `EXHAUST_CATALYST_OVERHEAT`
- `COOLING_DEGRADATION`

즉, **어떤 고장 패턴을 만들어 낼지 결정하는 값**이다.

#### 운전자 체감 이상

이 값은 사용자가 느낀 증상을 의미한다.

예:

- `EXHAUST_SMELL`
- `BURNING_SMELL`
- `VIBRATION`
- `NOISE`
- `POOR_ACCELERATION`

즉, **사용자가 먼저 느끼는 현상 태그**다.

#### 왜 지금은 고장 시나리오 쪽만 더 강하게 보이냐

현재 구현에서는 실제 simulator의 값 생성과 backend의 stub diagnosis가 `faultScenarioId` 영향을 더 직접적으로 받는다.

반면 `symptoms`는 현재 단계에서:

- metadata 성격이 강하고
- 설명/후속 해석 확장용 입력이며
- 현재 diagnosis 결과를 강하게 뒤집지는 않는다

따라서 지금은 사용자가 보기에 “증상을 뭘 고르든 결국 시나리오 선택 결과가 더 크게 나온다”고 느낄 수 있다.

이건 현재 구현 기준으로 맞는 해석이다.

---

### 3. 진단 시작과 시나리오 적용의 차이는 무엇인가

둘은 완전히 다른 버튼이다.

#### 시나리오 적용

- simulator 상태를 바꾼다.
- 어떤 고장 시나리오인지
- 어떤 gear/throttle/brake 인지
- 이후 생성될 센서 값이 어떻게 달라질지를 결정한다.

즉, **환경 설정 버튼**이다.

#### 진단 시작

- 현재 상태를 기준으로 backend에게 진단을 요청한다.
- simulator 내부 상태를 바꾸는 것이 아니라,
- “지금 이 상태를 평가하라”는 의미다.

즉, **평가 실행 버튼**이다.

정리하면:

- `시나리오 적용` = simulator를 원하는 상태로 바꾸기
- `진단 시작` = 바뀐 상태를 기준으로 diagnosis 수행하기

---

## simulator / console과 backend의 관계

현재 local 구조에서 console frontend는 backend를 거치지 않고 simulator를 직접 호출한다.

현재 관계:

- scenario-control -> simulator 직접 호출
- simulator -> backend 자동 진단 데이터 전송
- scenario-control -> backend 수동 진단 요청
- backend -> dashboard websocket push

즉, backend는 지금 구조에서 “console 제어 relay 서버”라기보다 다음 역할이 더 크다.

- Track A 수신
- Track B 자동 진단 수신
- 수동 진단 수행
- diagnosis + guidance 생성
- dashboard 반영

---

## AI stub / GPT stub 현재 동작

### Diagnosis stub

현재 `savecar.diagnosis.mode=stub`가 기본이다.

stub diagnosis는 대략 다음 규칙으로 동작한다.

- `scenarioActive=false` 또는 `scenarioId=NORMAL`이면 `NORMAL`
- 그 외 활성 시나리오면 `WATCH`

또한 주요 ECU 값으로 evidence를 구성한다.

예:

- `egrError`
- `dpfBank1DeltaPressure`
- `exhaustPressureBank1`
- `engineLoad`
- `coolantTemp`
- `intakeManifoldPressure`

### GPT stub

현재 `savecar.gpt.mode=stub`가 기본이다.

- `WATCH`일 때만 후속 가이드를 붙인다.
- checklist
- 운전자 설명
- 권장 조치
- 예상 비용
- 최종 요약

모두 구조화된 `WatchGuidance`로 dashboard에 전달한다.

---

## websocket 반영 방식

dashboard는 backend websocket에 연결해서 topic 두 개를 주로 본다.

- `/topic/telemetry/light`
- `/topic/diagnosis`

endpoint:

- `/ws`

의미:

- telemetry topic: speed, rpm, gear 같은 기본 주행값
- diagnosis topic: `NORMAL/WATCH`, anomalyProbability, causes, evidence, checklist, solution

즉, dashboard는 polling보다 websocket push 중심으로 반응한다.

---

## 패키지 구조와 파일 역할

### `common`

- `ApiPaths`
  - backend가 사용하는 HTTP 경로 상수
- `GearPosition`
  - 공통 gear enum
- `VehicleStatus`
  - `NORMAL | WATCH`

### `config`

- `WebSocketConfig`
  - websocket / STOMP endpoint와 broker 설정
- `WebClientConfig`
  - simulator, AI, GPT 호출용 WebClient 설정
- `WebCorsConfig`
  - local frontend와 backend 간 CORS 허용
- `SchedulingConfig`
  - scheduler 활성화

### `telemetry`

- `LightTelemetryController`
  - Track A 수신 endpoint
- `LightTelemetryRequest`
  - Track A 입력 DTO
- `LightTelemetryMessage`
  - dashboard push DTO
- `LightTelemetryService`
  - Track A 처리 계약
- `DefaultLightTelemetryService`
  - Track A를 websocket으로 push

### `simulator`

- `SensorDataController`
  - 자동 진단 Track B 수신
- `SimulatorClient`
  - simulator 상태 조회 계약
- `WebClientSimulatorClient`
  - simulator endpoint 호출 구현
- `LegacyTrackBRequest`
  - 현재 simulator가 보내는 10초 averaged payload
- `SimulatorSnapshotRequest`
  - newer samples 기반 snapshot payload
- `ManualDiagnosisRequest`
  - 수동 진단 요청 DTO
- `SimulatorDrivingState`
  - 현재 속도/rpm/gear 상태
- `SimulatorBufferStatus`
  - 자동 진단 buffer 상태
- `SimulatorLatestControl`
  - 마지막 적용 control 상태

### `diagnosis`

- `DiagnosisOrchestrationService`
  - 자동/수동 진단 흐름 계약
- `DefaultDiagnosisOrchestrationService`
  - 핵심 진단 오케스트레이션
- `DashboardDiagnosisController`
  - 수동 진단 endpoint
- `DiagnosisClient`
  - AI 진단 client 계약
- `StubDiagnosisClient`
  - local stub 진단 구현
- `WebClientDiagnosisClient`
  - 실제 AI server remote skeleton
- `SimulatorSnapshotMapper`
  - simulator snapshot -> AI request 변환
- `DiagnosisResult`, `CauseCandidate`, `EvidenceItem`
  - 공통 진단 결과 모델

### `gpt`

- `GptEnrichmentService`
  - WATCH 후속 가이드 생성 계약
- `DefaultGptEnrichmentService`
  - WATCH일 때만 guidance 생성
- `GptClient`
  - GPT client 계약
- `StubGptClient`
  - local stub guidance
- `WebClientGptClient`
  - 실제 GPT remote skeleton
- `WatchGuidance`
  - frontend로 가는 구조화된 가이드

### `websocket`

- `DashboardPushService`
  - dashboard push 계약
- `StompDashboardPushService`
  - 실제 STOMP push 구현
- `WebSocketDestinations`
  - topic 상수
- `DashboardDiagnosisMapper`
  - diagnosis result -> dashboard payload
- `DashboardCompatibilityMapper`
  - 호환용 payload 생성

### `history`

- `DiagnosisHistory`
  - 진단 이력 entity skeleton
- `DiagnosisHistoryRepository`
  - JPA repository skeleton
- `DiagnosisHistoryService`
  - 이력 저장 서비스 계약
- `NoOpDiagnosisHistoryService`
  - 현재는 no-op 구현

---

## 주요 endpoint 정리

### backend

- `POST /api/telemetry/light`
- `POST /api/diagnosis/track-b/auto`
- `POST /sensor/data` 호환 유지
- `POST /api/dashboard/diagnosis/request`

### simulator

- `POST /control`
- `GET /health`
- `GET /control/latest`
- `GET /simulator/driving-state`
- `GET /simulator/buffer-status`

### websocket

- `/ws`
- `/topic/telemetry/light`
- `/topic/diagnosis`

---

## 현재 개발 기본 모드

- `savecar.diagnosis.mode=stub`
- `savecar.gpt.mode=stub`
- dashboard websocket URL: `ws://localhost:8080/ws`

---

## 한 줄 정리

현재 backend는 다음처럼 이해하면 가장 쉽다.

- `시나리오 적용`으로 simulator 상태를 바꾼다.
- simulator는 그 상태로 센서 값을 만들고 10초마다 자동 진단 데이터를 보낸다.
- 사용자가 원하면 `진단 시작`으로 즉시 진단도 요청할 수 있다.
- backend는 그 입력을 받아 `NORMAL/WATCH`를 만들고 websocket으로 dashboard에 전달한다.
