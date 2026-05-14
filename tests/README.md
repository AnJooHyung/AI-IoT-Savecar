# Tests

## 역할
이 디렉터리는 Savecar 전반의 테스트 전략과 통합 시나리오 기준을 담는다. 현재 단계에서는 테스트 코드보다 테스트 계층과 검증 목표를 먼저 정의한다.

## API 계약
- Track A 계약: `VehicleTelemetry`
- Track B 계약: `EcuWindow`
- AI 결과 계약: `DiagnosisResult`
- WATCH 후속 계약: `WatchGuidance`

모든 테스트는 상태값을 `NORMAL | WATCH`로만 다룬다.

## 실행 명령
현재 단계는 테스트 전략 문서화 단계다. 아래 명령은 placeholder다.

```powershell
cd tests
# 향후 통합 테스트 러너 명령 추가 예정
```

## 테스트 전략
### Simulator 시나리오 테스트
- 정상 주행, 센서 편차, ECU 이상 시나리오를 합성할 수 있는지 검증한다.
- DPF 시나리오가 초기 범위에 포함되지 않는지 검증한다.

### Backend API/오케스트레이션 테스트
- Track A와 Track B가 분리된 흐름으로 처리되는지 검증한다.
- `WATCH` 이전에는 외부 API/LLM 호출이 발생하지 않는지 검증한다.

### AI 판정 로직 테스트
- 정상 기준 대비 오차 계산이 일관되게 수행되는지 검증한다.
- 반환 상태가 `NORMAL` 또는 `WATCH`만 되는지 검증한다.

### Frontend 렌더링/상태 전이 테스트
- 원-페이지 대시보드가 단일 상태 모델로 렌더링되는지 검증한다.
- `WATCH` 시에만 가이드/비용 섹션이 활성화되는지 검증한다.

### E2E 기준 시나리오
- Simulator가 Track A와 Track B를 생성한다.
- Backend가 Track A를 저장하고 Track B를 AI Server로 전달한다.
- AI Server가 `DiagnosisResult`를 반환한다.
- `WATCH`인 경우에만 Backend가 `WatchGuidance`를 생성한다.
- Frontend가 한 화면에서 결과를 표시한다.
