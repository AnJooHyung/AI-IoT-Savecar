# Backend

## 개요
`backend`는 Savecar에서 simulator, dashboard, 향후 ai-server/GPT 사이를 연결하는 중간 오케스트레이터다.

현재 개발 기본 모드는 아래와 같다.

- `savecar.diagnosis.mode=stub`
- `savecar.gpt.mode=stub`

즉, 아직 실제 AI Server와 외부 GPT가 없어도 simulator, scenario-control, dashboard를 한 번에 연결해서 흐름을 검증할 수 있게 만드는 것이 현재 backend의 1차 목적이다.

## 현재 전체 흐름

### 1. 시나리오 적용
`scenario-control`에서 `시나리오 적용` 버튼을 누르면 simulator의 `/control`로 요청이 들어간다.

흐름:

`scenario-control -> simulator(/control)`

이 요청은 backend를 거치지 않는다.  
여기서 바뀌는 것은 simulator 내부 상태다.

- `faultScenarioId`
- `symptoms`
- `triggerMode`
- `gear`
- `throttle`
- `brake`

즉, `시나리오 적용`은 **진단 시작 버튼이 아니라 simulator가 이후 어떤 센서값을 만들지 바꾸는 버튼**이다.

### 2. Track A 흐름
Track A는 simulator가 1초마다 backend로 보내는 기본 주행 telemetry다.

흐름:

`simulator -> POST /api/telemetry/light -> backend -> /topic/telemetry/light`

정책:

- Track A는 저장하지 않는다.
- 수신 즉시 websocket으로 dashboard에 push한다.
- payload 핵심 필드는 `speed`, `rpm`, `gear`다.

### 3. Track B 자동 진단 흐름
현재 simulator는 1초 샘플을 10초 누적한 뒤 averaged legacy payload를 backend로 자동 전송한다.

흐름:

`simulator -> POST /api/diagnosis/track-b/auto -> backend -> /topic/diagnosis`

호환용으로 아래 endpoint도 함께 받는다.

- `POST /sensor/data`

현재 local simulator가 보내는 실질적 자동 진단 payload는 `LegacyTrackBRequest` 형식이다.

### 4. Track B 수동 진단 흐름
dashboard 또는 scenario-control에서 `진단 시작`을 누르면 backend가 수동 진단 job을 시작한다.

흐름:

`dashboard/scenario-control -> POST /api/diagnoses/manual -> backend -> /topic/diagnosis`

중요:

- 현재 수동 진단은 simulator의 별도 10초 raw buffer endpoint를 다시 호출하지 않는다.
- backend가 `latest control`, `driving state`를 읽어 즉시 diagnosis를 만든다.
- 시작 응답으로 `jobId`를 돌려주고, 이후 websocket diagnosis payload에 같은 `jobId`를 포함한다.

## simulator / console 화면 의미

### 1. 진단 시작 방식이 왜 2개인가
두 방식은 **결과가 아니라 트리거 주체가 다르다.**

`AUTO_DETECT`

- simulator가 먼저 이상 패턴을 누적 감지한다.
- 1초 샘플을 10개 모아 자동으로 backend에 Track B를 전송한다.

`MANUAL_REQUEST`

- 사용자가 지금 당장 진단을 요청한다.
- backend가 simulator 현재 상태를 읽어 즉시 diagnosis를 만든다.

현재는 둘 다 최종적으로 backend diagnosis payload로 이어지기 때문에 체감상 비슷해 보일 수 있다. 하지만 설계상으로는 자동 감지와 사용자 직접 요청을 구분하기 위한 선택지다.

### 2. 고장 시나리오 선택과 운전자 체감 이상이 왜 분리돼 있나
역할이 다르다.

`faultScenarioId`

- simulator 내부 센서/ECU 합성 규칙을 바꾸는 값
- 현재 결과를 가장 직접적으로 좌우하는 값

`symptoms`

- 사용자가 체감한 이상 증상 metadata
- 현재 구현에서는 결과를 직접 바꾸기보다 설명 보조 입력 성격이 더 강하다

즉, 지금 구조에서는 `faultScenarioId`가 “실제 어떤 고장 패턴을 만들지”를 결정하고, `symptoms`는 “사용자가 무엇을 느꼈는지”를 태깅한다.

### 3. 시나리오 적용과 진단 시작의 차이
두 버튼은 완전히 다르다.

`시나리오 적용`

- simulator 상태 변경
- 이후 샘플 생성 규칙 변경

`진단 시작`

- 현재 상태를 기준으로 backend에게 평가 수행 요청
- 수동 진단 job 시작

즉:

- `시나리오 적용` = 환경 설정
- `진단 시작` = 현재 상태 평가 요청

## dashboard 최신 계약

현재 `frontend/dashboard`는 websocket뿐 아니라 REST 기반 진단 이력 기능도 같이 기대한다.

### WebSocket

- `/topic/telemetry/light`
- `/topic/diagnosis`

### 진단 websocket payload
`DashboardDiagnosisMessage`가 dashboard 최종 계약이다.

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
  - 응답: `{ jobId, status: "STARTED" }`
- `GET /api/diagnoses`
  - 최신순 진단 이력 목록
- `GET /api/diagnoses/{diagnosisId}`
  - 진단 상세 1건
- `POST /api/diagnoses/{diagnosisId}/review`
  - 해당 진단을 확인 완료 처리
- `GET /api/diagnoses/pending-count`
  - 아직 확인되지 않은 `WATCH` 개수

## 자동 진단 / 수동 진단 저장 방식
현재 단계에서는 JPA 영속화까지 바로 가지 않고, backend 메모리 저장소로 진단 이력을 관리한다.

이유:

- dashboard 최신 계약을 먼저 맞춰야 함
- simulator, scenario-control, dashboard 통합 동작 검증이 우선임
- 이후 통합 안정화 뒤 JPA 영속화로 확장 가능

현재 저장 대상:

- 자동 진단 결과
- 수동 진단 결과

현재 review 규칙:

- `NORMAL` 결과는 생성 시점에 사실상 확인 완료 성격으로 취급
- `WATCH`는 기본적으로 `reviewed=false`

## backend 패키지 구조

### `common`
- 공통 enum, 경로 상수
- `VehicleStatus`, `DiagnosisTriggerType`, `ApiPaths`

### `config`
- websocket, webclient, cors, scheduling 설정

### `telemetry`
- Track A light telemetry 수신 및 websocket broadcast

### `simulator`
- simulator 상태 조회 client
- Track B 자동 진단 payload 수신 DTO
- console relay skeleton

### `diagnosis`
- 자동/수동 진단 오케스트레이션
- AI 요청 모델
- dashboard가 기대하는 진단 흐름 조립

### `gpt`
- `WATCH`일 때만 후속 가이드 생성
- 현재는 stub 모드 기본

### `websocket`
- dashboard 최종 websocket payload
- compatibility payload
- websocket topic push

### `history`
- 진단 이력 저장 abstraction
- 현재는 in-memory 구현 사용
- 이후 JPA 확장 예정

## 핵심 파일

- [DefaultDiagnosisOrchestrationService.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/diagnosis/DefaultDiagnosisOrchestrationService.java)
  - 자동 진단, 수동 진단, 저장, websocket push를 한곳에서 조율
- [SensorDataController.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/simulator/controller/SensorDataController.java)
  - simulator 자동 진단 입력 수신
- [DiagnosesController.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/diagnosis/controller/DiagnosesController.java)
  - dashboard 최신 REST 계약 제공
- [DashboardDiagnosisMapper.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/websocket/DashboardDiagnosisMapper.java)
  - 내부 diagnosis 결과를 dashboard 최종 payload로 변환
- [InMemoryDiagnosisHistoryService.java](/C:/Capstone/savecar/backend/src/main/java/com/savecar/backend/history/InMemoryDiagnosisHistoryService.java)
  - 진단 이력 read/write/review/pending-count 관리

## 실행 명령

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat bootRun
```

## 테스트 명령

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test
```

Windows 로컬 환경에서 이전 `bootRun`, IDE 인덱싱, 바이러스 스캐너 때문에 `backend/build` 폴더가 잠기면 테스트가 오래 붙어 있거나 정리 단계에서 멈출 수 있다.  
그럴 때는 임시 빌드 디렉터리로 분리해서 실행하면 안정적이다.

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test -PsavecarBuildDir=C:/Users/<USER>/AppData/Local/Temp/savecar-backend-full-test
```

## 운영 원칙
앞으로 backend 구현이 바뀌면 아래를 함께 갱신한다.

- endpoint/contract가 바뀌면 `backend/README.md`
- 흐름이 바뀌면 관련 controller/service/mapper 주석

즉, backend에서는 **구현 변경 + README 갱신 + 핵심 주석 갱신**을 한 세트로 유지한다.
