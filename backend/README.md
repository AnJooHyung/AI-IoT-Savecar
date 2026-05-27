# Backend

## Shared Dev Defaults
- simulator default base URL: `http://100.86.18.56:8000`
- dashboard/backend default base URL: `http://100.86.18.56:8080`

## Track B Sequence Window
- Track B is now the main diagnosis contract based on `1-second x 10 samples` rather than a 10-second average payload.
- `POST /api/diagnosis/track-b/auto` accepts the sequence-based `EcuWindow` body.
- `GET /simulator/diagnosis-window/latest` also returns the same `EcuWindow` structure for manual diagnosis reuse.
- `scenarioTag`, `faultScenarioId`, and `symptoms` remain in the payload as metadata only.
- Each Track B sample now also carries `aiFeatures`, which mirrors the AI model feature set from `final_dataset.csv`.
- Backend diagnosis does not classify by `scenarioTag`; it classifies by the ECU signal sequence itself.
- Simulator fault selection is used only to generate a stronger sensor anomaly pattern. The backend chooses the final fault scenario from ECU values alone.

## Local AI Runtime
- Default diagnosis mode is now `python-local`.
- Spring Boot does not call a separate FastAPI server.
- Instead, backend launches `backend/python/ai_runner.py` as a local Python subprocess and passes one 10-step window.
- Required config:
  - `savecar.diagnosis.python-executable`
  - `savecar.diagnosis.python-runner-path`
  - `savecar.diagnosis.ai-package-dir`
  - `savecar.diagnosis.model-path`
- The local AI model is used as:
  - anomaly detector
  - problem feature generator
- Final Savecar scenario mapping (`DPF_BLOCKAGE`, `EXHAUST_CATALYST_OVERHEAT`, `COOLING_DEGRADATION`) is still decided inside backend.

## Rule-based Diagnosis Summary
- Primary diagnosis input:
  - `engineRpm`
  - `speedObd`
  - `engineLoad`
  - `engineCoolantTemperature`
  - `intakeAirTemperature`
  - `fuelFlowRatePerHour`
  - `throttlePosition`
  - `intakeManifoldPressure`
- Derived signals are kept in the Track B payload but are used only for evidence and small tie-break confirmation.
- Current rule-based scenarios:
  - `DPF_BLOCKAGE`
  - `EXHAUST_CATALYST_OVERHEAT`
  - `COOLING_DEGRADATION`
- Current rule emphasis:
  - `DPF_BLOCKAGE`: `dpfBank1DeltaPressure`, `exhaustPressureBank1`, `engineLoad`, `fuelFlowRatePerHour`
  - `EXHAUST_CATALYST_OVERHEAT`: `dpfBank1InletTemperature`, `engineCoolantTemperature`, `fuelFlowRatePerHour`, `engineLoad`
  - `COOLING_DEGRADATION`: `engineCoolantTemperature`, coolant rise, `intakeAirTemperature`, `engineLoad`

## Manual Diagnosis Note
- In `P`, manual diagnosis now reuses the last valid completed 10-second driving window.
- The current UI-selected fault scenario does not have to match that pinned window.
- The result is based on the last actual driving data, not on the newly selected scenario alone.

## 개요
`backend`는 Savecar에서 `simulator`, `dashboard`, 이후 `ai-server`와 GPT API 사이를 연결하는 Spring Boot 서비스다.

현재 기본 개발 모드는 아래와 같다.

- `savecar.diagnosis.mode=stub`
- `savecar.gpt.mode=stub`
- `savecar.gpt.model=gpt-5-mini`

즉 로컬 통합 단계에서는 실제 AI Server나 외부 GPT가 없어도 전체 흐름을 먼저 검증하고, 이후 remote client만 교체할 수 있게 구조를 유지한다.

## 주요 흐름

### Track A
- `simulator -> POST /api/telemetry/light -> backend -> /topic/telemetry/light`
- Track A는 DB에 저장하지 않는다.
- dashboard 실시간 표시용 `speed`, `rpm`, `gear`만 websocket으로 바로 push한다.

### Track B 자동 진단
- `simulator -> POST /api/diagnosis/track-b/auto -> backend -> /topic/diagnosis`
- `/sensor/data`는 호환 alias로 유지한다.
- 현재 simulator는 1초 샘플 10개를 묶은 sequence-based `EcuWindow`를 사용한다.

### Track B 수동 진단
- `dashboard/scenario-control -> POST /api/diagnoses/manual -> backend -> /topic/diagnosis`
- 응답은 즉시 `{ jobId, status: "STARTED" }`
- 실제 진단 결과는 지연 후 websocket으로 push한다.

## 수동 진단 정책

수동 진단은 더 이상 `latest control + current driving state`만으로 즉석 생성하지 않는다.

- `D/N/R`에서 요청:
  - 요청 시점 이후에 완성되는 최신 10초 주행 window를 사용한다.
- `P`에서 요청:
  - 새로운 정차 window를 수집하지 않고, 직전에 완성된 마지막 유효 주행 10초 window를 재사용한다.
- 최근 유효 주행 window가 없으면:
  - `POST /api/diagnoses/manual`은 `409 Conflict`를 반환한다.

### P 수동 진단의 유효 window 조건
- 같은 `vehicleId`
- 같은 `faultScenarioId / scenarioTag`
- `windowEnd`가 최근 30초 이내

### simulator 연동 endpoint
- `GET /simulator/diagnosis-window/latest`

backend는 이 endpoint에서 마지막 유효 주행 10초 window를 읽어 수동 진단에 사용한다.

## GPT 체크리스트 정책

현재 OpenAI `gpt-5-mini` 기준으로 `WATCH`일 때만 자가진단 체크리스트를 생성한다.

- 목적: `AI SELF CHECK` 단계용 질문 생성
- 질문 수: 3~5개
- 질문 성격: 체감 반복 질문이 아니라, 정차 후 사용자가 직접 확인할 수 있는 안전한 점검 질문
- 금지:
  - 뜨거운 부품 접촉
  - 하부 점검
  - 공구 사용
  - 정비 지식 전제 질문

현재 대상 시나리오:

- `DPF_BLOCKAGE`
- `EXHAUST_CATALYST_OVERHEAT`
- `COOLING_DEGRADATION`

## 자동 진단 이력 정책

자동 10초 진단은 모니터링용이므로 모든 결과를 이력에 저장하지 않는다.

- 수동 진단은 항상 저장
- 자동 `NORMAL -> NORMAL` 반복은 저장하지 않음
- 자동 `WATCH -> WATCH` 반복은 쿨다운 이후에만 다시 저장
- 자동 `WATCH -> NORMAL`은 복귀 이벤트로 저장
- 최근 짧은 시간 내 수동/자동이 사실상 같은 결과면 중복 이력으로 저장하지 않음

기본 쿨다운:

- `savecar.diagnosis.auto-watch-cooldown-seconds=300`

## WATCH 팝업 정책

- 같은 자동 `WATCH`가 반복돼도 매번 팝업을 다시 열지 않는다.
- 새로운 이력으로 인정되는 `WATCH`일 때만 팝업을 띄운다.
- 수동 진단 결과는 사용자가 직접 요청한 흐름이므로 별도 결과로 반영한다.

## 주요 REST / WebSocket 계약

### REST
- `POST /api/telemetry/light`
- `POST /api/diagnosis/track-b/auto`
- `POST /sensor/data`
- `POST /api/diagnoses/manual`
- `GET /api/diagnoses`
- `GET /api/diagnoses/{diagnosisId}`
- `POST /api/diagnoses/{diagnosisId}/review`
- `GET /api/diagnoses/pending-count`

### WebSocket
- `/topic/telemetry/light`
- `/topic/diagnosis`

## 중요한 파일

- `diagnosis/DefaultDiagnosisOrchestrationService`
  - 자동/수동 진단 orchestration
- `diagnosis/controller/DiagnosesController`
  - dashboard 수동 진단 시작, 이력, 상세, review API
- `simulator/client/WebClientSimulatorClient`
  - simulator 상태 및 최신 diagnosis window 조회
- `websocket/DashboardDiagnosisMapper`
  - 진단 결과를 dashboard payload로 변환
- `history/InMemoryDiagnosisHistoryService`
  - 자동 이력 쿨다운, review, pending count 정책

## CORS 메모

공유 개발 환경에서는 dashboard가 다른 PC IP에서 뜰 수 있으므로 backend `/api/**` CORS는 아래 공유망 pattern을 허용한다.

- `localhost`, `127.0.0.1`
- `100.*.*.*`
- `10.*.*.*`
- `192.168.*.*`
- `172.16.*.* ~ 172.31.*.*`

## 실행

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat bootRun
```

## 테스트

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test
```

Windows 파일 잠금 이슈가 있으면 임시 build 디렉터리를 지정한다.

```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test -PsavecarBuildDir=C:/Users/ajh02/AppData/Local/Temp/savecar-backend-test --no-daemon
```

## 운영 원칙

backend에서 계약이나 흐름이 바뀌면 아래를 같이 갱신한다.

- `backend/README.md`
- 관련 controller / service / mapper / client 주석

즉 backend 구현과 문서를 같이 유지한다.
