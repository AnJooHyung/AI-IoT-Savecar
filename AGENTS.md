# AGENTS.md

## 목적
이 문서는 Savecar 저장소에서 협업하는 사람과 에이전트가 같은 역할 분담과 아키텍처 기준으로 작업하도록 만드는 운영 규칙 문서다.

## 담당 범위
### 사용자 본인
- `backend` 실제 구현 담당
- Java Spring Boot 기반 Backend 설계 및 구현 담당
- WebSocket push, AI Server 연동, 외부 GPT API 연동 가능 범위 담당

### frontend 팀
- `dashboard` 구현 담당
- `console` 프론트 구현 담당이 아니라, UI 분리 개념만 공유한다.

### simulator/console 조작팀
- `simulator` 구현 담당
- `console` 구현 담당

### AI 팀
- `ai-server` 내부 AI 모델과 진단 로직 담당

## 외부 협업 폴더 원칙
- `frontend/`, `simulator/`, `ai-server/`는 팀원 코드가 나중에 들어올 외부 협업 영역이다.
- 이 코드는 `git clone`, `git pull`, `submodule`, 복사 방식 등으로 유입될 수 있다.
- Codex는 해당 폴더의 구현 파일을 만들거나 수정하지 않는다.
- 예외적으로 `README.md` 같은 계약 문서만 수정할 수 있다.
- 폴더가 완전히 비어 있을 때만 `.gitkeep` 추가를 허용한다.
- `package.json`, `pyproject.toml`, `src/`, 기타 구현 파일/폴더를 선제 생성하지 않는다.

## Backend 작업 원칙
- Backend는 Java Spring Boot로 구현한다.
- 사용자는 `backend` 외 실제 구현 파일을 수정하지 않는다.
- `backend/`만 구현한다.
- `frontend`, `simulator`, `ai-server`에는 README나 API 계약 문서 외 구현 코드를 만들지 않는다.
- 다른 팀 영역을 변경해야 할 경우 먼저 문서 계약을 맞추고 실제 구현은 담당 팀이 수행한다.
- 외부 GPT API 연동 코드는 `backend/` 안에 작성한다.
- Backend는 팀원 코드가 나중에 들어온다는 전제로 interface, client, DTO를 계약 기반으로 설계한다.
- 팀원 코드가 들어오면 실제 API에 맞춰 Backend client를 조정할 수 있게 구조화한다.

## 서비스별 책임
### Backend
- Simulator의 Track A `VehicleTelemetry` 수신
- Track A를 DB에 저장하지 않고 dashboard로 WebSocket push
- Track B 자동 수집형 `EcuWindow` 수신
- dashboard의 수동 진단 요청을 받아 simulator에 최근 10초 window 요청
- 수신한 `EcuWindow`를 AI Server로 전달
- `DiagnosisResult` 수신
- `WATCH`일 때만 외부 GPT API 호출
- AI Server 결과와 GPT JSON 결과를 통합해 dashboard로 WebSocket push
- console 조작 결과로 simulator가 보내는 ECU 값 변화를 수신해 dashboard에 반영

### Simulator / Console
- console에서 시나리오 시작/중지, throttle, brake, gear 조작 제공
- simulator에서 각 ECU별 1초 데이터 생성
- Track B 자동 수집형 10초 window 생성 및 Backend 전송
- Backend의 수동 진단 요청 시 최근 10초 `EcuWindow` 전송
- console 조작 결과에 맞는 ECU 값 생성 후 Backend 전송

### AI Server
- `NORMAL/WATCH` 판단
- 정상값 대비 오차 계산
- 임계점 초과 정도 계산
- 원인 후보와 `confidence`, `evidence` 반환
- 체크리스트, 권장 조치, 비용 생성은 비담당

### Dashboard
- 실시간 차량 상태 표시
- 진단 결과 표시
- `진단` 버튼 제공
- `WATCH` 시 후속 가이드 표시

### Frontend / Console 구현 경계
- `frontend`는 화면 영역 개념상 `dashboard`와 `console`으로 분리된다.
- 실제 구현은 Backend 담당 범위가 아니다.
- `dashboard`와 `console` 관련 실제 코드 생성 및 수정은 해당 담당 팀이 수행한다.

## 상태값 정책
- 전 서비스 공통 상태 enum은 `NORMAL | WATCH`만 사용한다.
- `RISK`, `CRITICAL`, `DANGER`는 문서, 코드, UI, 테스트 어디에도 도입하지 않는다.
- Track A와 Track B를 섞지 않는다.

## GPT 연동 정책
- GPT API는 `WATCH` 확정 이후에만 호출한다.
- GPT 응답은 반드시 JSON으로 파싱한다.
- GPT 자유 텍스트 raw 응답을 그대로 frontend에 전달하지 않는다.
- frontend에는 구조화된 `WatchGuidance`만 전달한다.

## API 계약 변경 원칙
- 공통 계약 이름은 `VehicleTelemetry`, `EcuWindow`, `DiagnosisResult`, `WatchGuidance`로 유지한다.
- Track B는 자동 수집형과 수동 진단형 두 트리거를 허용하되 동일한 `EcuWindow` 계약을 사용한다.
- 계약 변경 시 최소한 `README.md`, `backend/README.md`, 관련 서비스 README를 함께 갱신한다.
- 판정 상태를 늘리는 방식의 변경은 금지한다.
- Backend 연동 코드는 강결합 구현이 아니라 교체 가능한 client/DTO 구조로 유지한다.
- 실제 외부 팀 API가 들어오면 Backend 내부 client와 DTO 매핑을 조정한다.

## 금지사항
- `NORMAL`, `WATCH` 외 상태 도입
- `RISK`, `CRITICAL`, `DANGER` 사용
- `WATCH` 확정 전 GPT 호출
- GPT raw 텍스트를 frontend로 직접 전달
- Track A와 Track B 목적 혼합
- DPF 우선 구현
- 자유 입력형 챗봇 UI 도입
- `frontend/`, `simulator/`, `ai-server/` 내부 구현 파일 선제 생성
