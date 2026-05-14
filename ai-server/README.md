# AI Server

## 역할
Python FastAPI AI Diagnosis Server는 Track B `EcuWindow`를 입력받아 정상 기준과 관측값의 오차를 계산하고 `NORMAL` 또는 `WATCH`만 반환하는 진단 전용 서비스다.

## 책임과 비책임
- 책임
  - `EcuWindow` 입력 정규화
  - 정상 기준 대비 오차 계산
  - `DiagnosisResult` 반환
- 비책임
  - Track A 실시간 수집
  - 외부 API/LLM 호출
  - 체크리스트, 조치 가이드, 정비 비용 생성

## API 계약
### 진단 입력 계약
- 이름: `EcuWindow`
- 방향: Backend -> AI Server
- 필드 개요
  - `vehicleId`
  - `windowStart`
  - `windowEnd`
  - `ecuSignals`
  - `nodeSignals`
  - `scenarioTag`

### 진단 응답 계약
- 이름: `DiagnosisResult`
- 방향: AI Server -> Backend
- 필드 개요
  - `vehicleId`
  - `timestamp`
  - `status`
  - `anomalyScore`
  - `observedSignals`
  - `baselineReference`

`status`는 반드시 `NORMAL` 또는 `WATCH`만 반환한다. `RISK`, `CRITICAL`, `DANGER`는 사용하지 않는다.

## 실행 명령
현재 단계는 문서 우선 초기화 단계다. 아래 명령은 placeholder다.

```powershell
cd ai-server
# python -m venv .venv
# .venv\Scripts\Activate.ps1
# pip install -r requirements.txt
# uvicorn app:app --reload --port 8200
```

## 테스트 전략
- 정상 입력 window에서 `NORMAL`이 반환되는지 검증한다.
- 이상 편차가 임계치를 넘는 window에서 `WATCH`가 반환되는지 검증한다.
- 반환 상태가 `NORMAL | WATCH` 범위를 벗어나지 않는지 검증한다.
- Backend가 후속 가이드 생성을 담당하고 AI Server는 판정만 수행하는지 경계를 검증한다.
