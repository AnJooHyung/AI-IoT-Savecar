# Save Car Dashboard

Save Car IVI 대시보드 프론트엔드입니다.  
실시간 telemetry, 자동진단, 상세진단, 수동진단 결과를 backend REST/WebSocket과 연동해 표시합니다.

## 로컬 프론트 + ngrok 백엔드 운영

마이크 기능을 유지하려면 프론트를 반드시 `http://localhost:5173`에서 열어야 합니다.

- 프론트: 각 사용자 PC에서 로컬 실행
- 백엔드: ngrok HTTPS 주소로 연결
- 권장 backend 주소:
  - `https://geitonogamous-aprioristically-king.ngrok-free.dev`
  - `wss://geitonogamous-aprioristically-king.ngrok-free.dev/ws`

이 방식은 다른 사람이 바로 외부 URL만 눌러 쓰는 배포가 아닙니다.  
각 사용자가 자신의 PC에서 프론트를 실행해야 마이크가 안정적으로 동작합니다.

## 환경 변수

`.env.local` 파일을 만들고 아래 값을 설정합니다.

```env
VITE_BACKEND_BASE_URL=https://geitonogamous-aprioristically-king.ngrok-free.dev
VITE_BACKEND_WS_URL=wss://geitonogamous-aprioristically-king.ngrok-free.dev/ws
```

설명:

- `VITE_BACKEND_BASE_URL`: backend REST API 주소
- `VITE_BACKEND_WS_URL`: backend STOMP WebSocket 주소

예시는 [`.env.example`](/C:/Capstone/savecar/frontend/dashboard/.env.example:1)에 있습니다.

## 실행

### 1. 의존성 설치

```bash
npm install
```

### 2. 로컬 개발 서버 실행

```bash
npm run dev
```

접속 주소:

- `http://localhost:5173`

`http://사설IP:5173`로 접속하면 브라우저 마이크 권한이 막힐 수 있으므로 권장하지 않습니다.

### 3. LAN 테스트가 꼭 필요한 경우

```bash
npm run dev:lan
```

이 모드는 외부 기기 접속 테스트용입니다.  
마이크 기능 확인 목적이면 `npm run dev`를 우선 사용합니다.

### 4. 빌드

```bash
npm run build
```

### 5. 프리뷰

```bash
npm run preview
```

## 연결 계약

### REST

- `GET /api/diagnoses`
- `GET /api/diagnoses/{diagnosisId}`
- `POST /api/diagnoses/{diagnosisId}/review`
- `GET /api/diagnoses/pending-count`
- `POST /api/diagnoses/manual`
- `POST /api/diagnoses/{diagnosisId}/detail/start`
- `GET /api/diagnoses/{diagnosisId}/detail`
- `POST /api/diagnoses/{diagnosisId}/detail/answer`

### WebSocket

- endpoint: `VITE_BACKEND_WS_URL`
- topic:
  - `/topic/telemetry/light`
  - `/topic/diagnosis`

## 확인 체크리스트

- `localhost:5173`에서 마이크 버튼이 활성화되는지
- 수동진단 음성 입력 시작/종료가 동작하는지
- REST 요청이 ngrok backend로 성공하는지
- WebSocket이 `wss://.../ws`로 연결되는지
- ngrok 주소 변경 시 `.env.local`만 바꿔 재연결되는지
