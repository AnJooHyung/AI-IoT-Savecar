# Save Car Front

차량 예지보전(Preventive Maintenance) 시나리오를 위한 IVI 대시보드 프론트엔드입니다.  
실시간 텔레메트리와 AI 진단 결과를 받아 차량 상태, 이상 경고, 자가점검, 후속 가이드를 하나의 흐름으로 보여줍니다.

## 현재 동작 방식

- 프론트는 mock fallback 없이 항상 실제 백엔드와 연결됩니다.
- REST API와 WebSocket 주소는 환경 변수로만 주입합니다.
- 초기 연결 준비, 수동 진단 요청/대기, 내역 조회, 상세 조회 시 전역 로딩 오버레이를 표시합니다.
- 백엔드 주소 누락, WebSocket 연결 실패, 초기 REST 조회 실패 시 사용자에게 재시도 가능한 연결 오류 UI를 표시합니다.

## 주요 기능

- 실시간 주행 상태 표시
  - 속도, RPM, 기어, 차량 상태를 대시보드로 표시합니다.
- WATCH 이상 감지 알림
  - 진단 결과 수신 시 경고 화면으로 전환합니다.
- 수동 진단 요청 플로우
  - `진단 요청` 버튼으로 수동 진단 job을 시작합니다.
  - 요청 전송 중과 결과 대기 중에 전역 로딩 피드백을 제공합니다.
  - 수동 진단 진행 중에는 자동 진단 결과 화면 전환을 일시 보류합니다.
- 자가점검 플로우
  - P 기어 상태에서만 상세 점검을 진행할 수 있습니다.
- 진단 내역/상세 조회
  - 전체 진단 내역과 개별 결과 상세를 조회할 수 있습니다.
- 연결 실패 UX
  - 초기 연결 실패 시 재시도 버튼이 있는 오류 패널을 표시합니다.

## 기술 스택

- React 18
- TypeScript
- Vite
- Zustand
- Tailwind CSS
- Framer Motion
- Lucide React
- STOMP over WebSocket (`@stomp/stompjs`)

## 실행 방법

### 1. 패키지 설치

```bash
npm install
```

### 2. 환경 변수 설정

로컬 `.env` 파일을 만들고 아래 값을 채워 주세요.

```env
VITE_BACKEND_BASE_URL=http://your-backend-host:8080
VITE_BACKEND_WS_URL=ws://your-backend-host:8080/ws
```

- `VITE_BACKEND_BASE_URL`
  - REST API 서버 주소입니다.
- `VITE_BACKEND_WS_URL`
  - STOMP WebSocket endpoint 주소입니다.
- 두 값이 없거나 URL 형식이 잘못되면 앱 초기 진입 시 연결 오류 UI가 표시됩니다.

예시 파일은 [`.env.example`](/Users/heejiryu/Desktop/save-car-front/.env.example:1) 에 있습니다.

### 3. 개발 서버 실행

```bash
npm run dev
```

### 4. 빌드

```bash
npm run build
```

### 5. 프리뷰 실행

```bash
npm run preview
```

## 폴더 구조

```text
save-car-front/
├── src/
│   ├── api/                  # REST / WebSocket 연동 로직
│   ├── components/
│   │   ├── cluster/          # 주행 계기판 UI
│   │   ├── common/           # 공통 버튼, 오버레이, 오류 패널
│   │   ├── dashboard/        # 메인/알림/점검/결과 화면
│   │   ├── diagnosis/        # 진단 근거, 원인 후보, 결과 카드
│   │   └── layout/           # 전체 레이아웃 프레임
│   ├── hooks/
│   ├── store/
│   ├── types/
│   ├── App.tsx
│   └── main.tsx
├── .env.example
├── package.json
└── README.md
```

## 백엔드 연동 계약

### WebSocket

- endpoint
  - `VITE_BACKEND_WS_URL`
- subscribe topic
  - `/topic/telemetry/light`
  - `/topic/diagnosis`

### 수동 진단 시작 API

- method
  - `POST`
- endpoint
  - `/api/diagnoses/manual`
- expected response

```json
{
  "jobId": "manual-job-001",
  "status": "STARTED"
}
```

### 진단 내역 관련 API

- `GET /api/diagnoses`
- `GET /api/diagnoses/:diagnosisId`
- `POST /api/diagnoses/:diagnosisId/review`
- `GET /api/diagnoses/pending-count`

### Telemetry payload

```json
{
  "speed": 58,
  "rpm": 2310,
  "gear": "D"
}
```

### Diagnosis payload

```json
{
  "diagnosisId": "diag-001",
  "detectedAt": "2026-05-19T10:00:00+09:00",
  "reviewed": false,
  "status": "WATCH",
  "triggerType": "MANUAL",
  "jobId": "manual-job-001",
  "title": "냉각계통 이상",
  "anomalyProbability": 68,
  "message": "점진적 이상 징후가 감지되었습니다.",
  "evidence": [],
  "causes": [],
  "checklist": [],
  "solution": {
    "primaryCause": "냉각팬 모터 이상",
    "probability": 72,
    "drivingAdvice": "단거리 주행은 가능하지만 장시간 정체 구간은 피하는 것을 권장합니다.",
    "maintenanceAdvice": "냉각팬 작동 여부와 냉각수 누수 여부를 우선 점검하세요.",
    "recommendedInspection": "2주 내 냉각계통 점검 권장",
    "estimatedCost": "150,000원 ~ 300,000원",
    "evidenceTags": ["냉각수 온도", "RPM 불규칙", "팬 소음"]
  }
}
```

## 확인 체크리스트

- env 누락 시 하드코딩 주소로 연결되지 않아야 합니다.
- 앱 초기 진입 시 연결 준비 오버레이가 표시되어야 합니다.
- 초기 REST/WS 연결 실패 시 재시도 가능한 오류 UI가 보여야 합니다.
- 수동 진단 요청 직후 로딩 피드백이 즉시 보여야 합니다.
- 수동 `NORMAL` 결과는 메인 화면 유지 + 안내 메시지로 처리되어야 합니다.
- 수동 `WATCH` 결과는 기존 경고 흐름으로 진입해야 합니다.
- 진단 내역 목록/상세 조회 중 무반응 구간이 없어야 합니다.
