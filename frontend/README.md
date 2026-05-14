# Frontend

## 역할
React + TypeScript Frontend는 Savecar 결과를 보여주는 원-페이지 진단 대시보드다. 사용자가 여러 화면을 이동하지 않고 한 화면에서 실시간 상태, 최근 진단, WATCH 후속 가이드를 확인할 수 있어야 한다.

## 책임과 비책임
- 책임
  - 최신 Track A 주행 상태 표시
  - 최신 `DiagnosisResult` 표시
  - `WATCH`일 때 `WatchGuidance`를 강조 표시
  - 단일 dashboard state model 유지
- 비책임
  - 자유 입력형 챗봇 제공
  - AI 판정 계산
  - 외부 API/LLM 직접 호출

## API 계약
### 대시보드 조회 모델
- 주요 데이터
  - 최신 `VehicleTelemetry`
  - 최신 `DiagnosisResult`
  - 최근 WATCH 이력
  - 최신 `WatchGuidance` 존재 여부

### 화면 구성 원칙
- 단일 페이지 안에서 섹션 상태가 갱신되는 구조를 사용한다.
- 페이지 라우팅 중심 앱 구조를 우선하지 않는다.
- 자유 입력형 챗봇 UI를 만들지 않는다.

### 상태 표현 규칙
- 상태 배지는 `NORMAL`, `WATCH`만 사용한다.
- `WATCH`가 아닐 때 체크리스트/비용 영역은 비활성 또는 축약 상태로 표현한다.

## 실행 명령
현재 단계는 구현 전 문서 기준 수립 단계다. 아래 명령은 placeholder다.

```powershell
cd frontend
# npm install
# npm run dev
```

## 테스트 전략
- 단일 화면에서 Track A 요약, 진단 결과, WATCH 가이드가 함께 렌더링되는지 검증한다.
- `NORMAL`과 `WATCH` 상태 전이에 따라 화면 섹션이 올바르게 바뀌는지 검증한다.
- 다중 페이지 이동이나 채팅 입력창이 기본 UX로 들어가지 않는지 검증한다.
- polling 또는 subscription 기반 갱신 시 상태 모델이 깨지지 않는지 검증한다.
