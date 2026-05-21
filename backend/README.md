# Backend

## 개요
`backend`는 Savecar에서 `simulator`, `dashboard`, 향후 `ai-server`, 외부 GPT API 사이를 연결하는 중간 오케스트레이션 서비스다.

현재 로컬 개발 기본 모드는 아래와 같다.

- `savecar.diagnosis.mode=stub`
- `savecar.gpt.mode=stub`

즉, 실제 AI Server와 GPT가 아직 완전히 붙지 않아도 `simulator -> backend -> dashboard` 흐름을 먼저 검증할 수 있게 만드는 것이 현재 backend의 1차 목적이다.

## 현재 전체 흐름

### 1. 시나리오 적용
`scenario-control`에서 `시나리오 적용` 버튼을 누르면 simulator의 `/control`로 요청이 들어간다.

흐름:

`scenario-control -> simulator(/control)`

이 요청은 backend를 거치지 않는다. 여기서 바뀌는 것은 simulator 내부 상태다.

- `faultScenarioId`
- `symptoms`
- `triggerMode`
- `gear`
- `throttle`
- `brake`

즉 `시나리오 적용`은 진단 시작 버튼이 아니라, simulator가 이후 어떤 센서/ECU 값을 만들지 바꾸는 환경 설정이다.

### 2. Track A 흐름
Track A는 simulator가 1초마다 backend로 보내는 가벼운 주행 telemetry다.

흐름:

`simulator -> POST /api/telemetry/light -> backend -> /topic/telemetry/light`

정책:

- Track A는 DB에 저장하지 않는다.
- backend는 수신 즉시 websocket으로 dashboard에 push한다.
- 현재 dashboard가 쓰는 필드는 `speed`, `rpm`, `gear`다.

### 3. Track B 자동 진단 흐름
현재 simulator는 1초 샘플을 10개 누적한 뒤 averaged legacy Track B payload를 backend로 자동 전송한다.

흐름:

`simulator -> POST /api/diagnosis/track-b/auto -> backend -> /topic/diagnosis`

호환용 endpoint도 유지한다.

- `POST /sensor/data`

현재 로컬 simulator가 보내는 주 payload는 `LegacyTrackBRequest` 형식이다.

### 4. Track B 수동 진단 흐름
dashboard 또는 scenario-control에서 `진단 요청`을 누르면 backend가 수동 진단 job을 시작한다.

흐름:

`dashboard/scenario-control -> POST /api/diagnoses/manual -> backend -> /topic/diagnosis`

중요:

- 현재 수동 진단은 simulator의 별도 10초 raw buffer endpoint를 다시 호출하지 않는다.
- backend가 수동 진단 job을 시작하고, 설정된 지연 시간 동안 collecting 상태를 유지한다.
- 지연 시간이 끝나면 backend가 simulator의 최신 control / driving state를 읽어 진단 결과를 만든다.
- 수동 진단 websocket payload에는 같은 `jobId`와 `triggerType=MANUAL`이 포함된다.

## simulator / console 화면 의미

### 1. 진단 시작 방식이 왜 2개인가
두 방식은 결과가 아니라 트리거 주체가 다르다.

`AUTO_DETECT`

- simulator가 먼저 이상 신호를 10초간 누적한다.
- 10초 window가 완성되면 자동으로 backend에 Track B를 보낸다.

`MANUAL_REQUEST`

- 사용자가 직접 버튼으로 진단을 요청한다.
- backend가 수동 진단 job을 시작하고, 수집 지연 후 결과를 dashboard에 push한다.

현재는 둘 다 최종적으로 backend diagnosis payload로 이어지므로 비슷하게 보일 수 있지만, 설계상으로는 자동 감지와 사용자 직접 요청을 구분하기 위한 선택지다.

### 2. 고장 시나리오 선택과 운전자 체감 이상이 왜 분리돼 있나
역할이 다르다.

`faultScenarioId`

- simulator 내부 센서/ECU 합성 규칙을 바꾸는 주 입력이다.
- 현재 결과를 가장 직접적으로 좌우하는 값이다.

`symptoms`

- 사용자가 느낀 증상을 태깅하는 metadata다.
- 현재 구현에서는 결과를 직접 결정하기보다 설명/보조 입력 성격이 강하다.

즉 지금 구조에서는 `faultScenarioId`가 실제 고장 패턴을 만들고, `symptoms`는 사용자가 무엇을 느꼈는지 표현한다.

### 3. 시나리오 적용과 진단 시작의 차이
두 버튼은 완전히 다른 역할이다.

`시나리오 적용`

- simulator 상태를 바꾼다.
- 이후 생성될 샘플의 성격을 바꾼다.

`진단 시작`

- 현재 상태를 기준으로 진단을 수행하라는 트리거다.
- 자동 진단을 기다리지 않고 사용자가 직접 확인하고 싶을 때 사용한다.

정리하면:

- `시나리오 적용` = 환경 설정
- `진단 시작` = 평가 요청

## dashboard 최신 계약

### WebSocket

- `/topic/telemetry/light`
- `/topic/diagnosis`

### 진단 websocket payload
현재 dashboard가 기대하는 최종 계약은 `DashboardDiagnosisMessage`다.

주요 필드:

- `diagnosisId`
- `detectedAt`
- `reviewed`
- `status`
- `triggerType`
- `jobId`
- `title`
- `anomalyProbability`
- `message`
- `evidence`
- `causes`
- `checklist`
- `solution`

정책:

- `triggerType`은 `AUTO | MANUAL`
- `status`는 `NORMAL | WATCH`만 사용
- `WATCH`에서만 GPT 가이드를 붙인다

### REST API

- `POST /api/diagnoses/manual`
- `GET /api/diagnoses`
- `GET /api/diagnoses/{diagnosisId}`
- `POST /api/diagnoses/{diagnosisId}/review`
- `GET /api/diagnoses/pending-count`

설명:

- `POST /api/diagnoses/manual`
  - 수동 진단 job 시작
  - 응답: `{ "jobId": "...", "status": "STARTED" }`
- `GET /api/diagnoses`
  - 최신순 진단 이력 목록
- `GET /api/diagnoses/{diagnosisId}`
  - 진단 상세 1건
- `POST /api/diagnoses/{diagnosisId}/review`
  - 해당 진단을 확인 완료 처리
- `GET /api/diagnoses/pending-count`
  - 아직 확인되지 않은 `WATCH` 건수

## 현재 NORMAL / WATCH 동작 방식

### 자동 진단
- simulator가 보내는 Track B 자동 진단 payload의 `scenarioTag`가 `NORMAL`이면 backend는 `NORMAL`로 본다.
- `scenarioTag`가 `NORMAL`이 아니면 backend는 `WATCH`로 본다.

### 수동 진단
- 수동 진단도 동일하게 현재 simulator 상태를 기준으로 `NORMAL | WATCH`만 만든다.
- 수동 진단은 바로 완료하지 않고, 지정된 수집 지연 시간 후 결과를 push한다.

### review와 pending count
- `NORMAL` 결과는 생성 시점에 사실상 확인 완료 성격으로 취급한다.
- `WATCH`는 기본적으로 `reviewed=false`다.
- pending count는 `WATCH && !reviewed` 건수다.

## 진단 이력 저장 방식
현재 단계에서는 JPA 영속화보다 통합 동작을 우선한다.

현재 저장 범위:

- 자동 진단 결과
- 수동 진단 결과

현재 저장 구현:

- `InMemoryDiagnosisHistoryService`

이유:

- dashboard가 요구하는 history / detail / review / pending-count 계약을 먼저 만족시키기 위해서다.
- 흐름이 안정화되면 이후 JPA 기반 영속화로 확장할 수 있다.

### 자동 진단 이력 저장 정책
자동 진단은 10초마다 계속 발생하므로, 모든 결과를 이력으로 쌓지 않는다.

현재 정책:

- 수동 진단은 항상 저장
- 자동 `WATCH`는 첫 감지 시 저장
- 자동 `WATCH -> WATCH`는 같은 상태가 계속 이어질 경우 쿨다운 이후에만 다시 저장
- 자동 `WATCH -> NORMAL`은 복귀 이벤트로 저장
- 자동 `NORMAL -> NORMAL`은 저장하지 않음

즉 자동 진단은 "모니터링" 중심이고, 이력은 "상태 변화 이벤트" 중심으로 남긴다.

기본 쿨다운 설정:

- `savecar.diagnosis.auto-watch-cooldown-seconds=300`
- 기본값 5분

## 패키지 구조

### `common`
- 공통 enum과 경로 상수
- `VehicleStatus`, `DiagnosisTriggerType`, `ApiPaths`

### `config`
- websocket, webclient, cors, scheduling 설정

### `telemetry`
- Track A 수신과 websocket broadcast

### `simulator`
- simulator 상태 조회 client
- Track B 자동 진단 payload DTO
- 호환용 controller

### `diagnosis`
- 자동 진단 / 수동 진단 오케스트레이션
- AI 요청 모델
- dashboard가 기대하는 진단 흐름 조립

### `gpt`
- `WATCH`일 때만 후속 가이드 생성
- 현재는 stub 기본

### `websocket`
- dashboard 전용 websocket payload
- compatibility payload
- websocket topic push

### `history`
- 진단 이력 저장 abstraction
- 현재는 in-memory 구현 사용

## 핵심 파일

- [DefaultDiagnosisOrchestrationService.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/diagnosis/DefaultDiagnosisOrchestrationService.java)
  - Track B 자동/수동 진단과 websocket push를 한 곳에서 조율
- [SensorDataController.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/simulator/controller/SensorDataController.java)
  - simulator의 자동 진단 payload 수신
- [DiagnosesController.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/diagnosis/controller/DiagnosesController.java)
  - dashboard용 REST 계약 제공
- [DashboardDiagnosisMapper.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/websocket/DashboardDiagnosisMapper.java)
  - 내부 진단 결과를 dashboard 최종 payload로 변환
- [InMemoryDiagnosisHistoryService.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/history/InMemoryDiagnosisHistoryService.java)
  - 이력 저장, 상세 조회, review, pending-count 관리

## 실행 명령

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat bootRun
```

## 테스트 명령

일반:

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test
```

Windows 파일 잠금 때문에 `build` 정리 단계에서 오래 걸릴 때는 임시 build 디렉터리로 실행하는 편이 안정적이다.

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test -PsavecarBuildDir=C:/Users/ajh02/AppData/Local/Temp/savecar-backend-test --no-daemon
```

## 운영 원칙

앞으로 backend에서 계약이나 흐름을 바꾸면 아래를 함께 갱신한다.

- `backend/README.md`
- 관련 controller / service / mapper 주석

즉 backend는 구현과 문서, 주석을 같이 유지하는 것을 기본 원칙으로 한다.
