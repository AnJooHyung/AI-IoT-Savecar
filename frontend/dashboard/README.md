# Save Car Front

차량 예지보전(Preventive Maintenance) 시나리오를 위한 IVI 대시보드 프론트엔드 프로젝트입니다.  
실시간 주행 데이터와 이상 진단 결과를 바탕으로 운전자에게 현재 차량 상태를 직관적으로 보여주고, 자가점검과 후속 안내까지 하나의 흐름으로 연결하는 것을 목표로 합니다.

## 프로젝트 소개

이 프로젝트는 차량의 경량 텔레메트리 데이터와 AI 진단 결과를 실시간으로 받아, 차량 상태를 시각화하고 이상 징후가 감지되었을 때 운전자에게 단계적으로 안내하는 대시보드입니다.

현재는 `mock` 데이터를 기반으로 화면과 사용자 흐름을 구현해두었고, 이후에는 백엔드 WebSocket API와 연결해 실제 진단 데이터를 반영할 예정입니다.

핵심 사용자 흐름은 아래와 같습니다.

1. 메인 대시보드에서 실시간 주행 정보 확인
2. 이상 징후 감지 시 WATCH 알림 표시
3. 정차(P 기어) 상태에서 자가점검 진행
4. 자가점검 응답과 센서 근거를 바탕으로 분석 결과 확인
5. 추후 전체 내역, 진단 저장, 정비 예약 기능으로 확장

## 주요 기능

- 실시간 주행 상태 표시
  - 속도, RPM, 기어, 차량 상태를 대시보드 형태로 표시합니다.
- WATCH 이상 감지 알림
  - 진단 결과 수신 시 메인 화면에서 경고 상태로 전환합니다.
- 자가점검 플로우
  - P 기어 상태에서만 상세점검을 진행할 수 있도록 제어합니다.
- 진단 근거 및 원인 후보 시각화
  - 센서 이상 근거와 원인 후보를 분리된 화면에서 보여줍니다.
- 결과 가이드 제공
  - 주행 권장사항, 점검 권장사항, 예상 비용 등을 한 화면에서 안내합니다.
- Mock / 실 API 전환 구조
  - `VITE_USE_MOCK` 환경 변수로 mock 모드와 실제 WebSocket 연동 모드를 전환할 수 있습니다.
- 백엔드 재분석 연동 예정
  - 자가점검 답변을 백엔드로 보내고, 재계산된 진단 결과를 다시 반영하는 구조로 확장할 예정입니다.
- 후속 기능 구현 예정
  - 전체 내역 화면
  - 진단 저장
  - 정비 예약
  - WebSocket 연결 실패 시 사용자용 에러 UI

## 기술 스택

- Frontend
  - React 18
  - TypeScript
  - Vite
- State Management
  - Zustand
- Styling / UI
  - Tailwind CSS
  - Framer Motion
  - Lucide React
- Realtime Communication
  - SockJS
  - STOMP (`@stomp/stompjs`)

## 화면 미리보기

현재 저장소에는 별도 스크린샷 이미지가 포함되어 있지 않지만, 아래 흐름으로 화면이 구성되어 있습니다.

- `Main Dashboard`
  - 기본 주행 정보와 차량 상태를 보여주는 메인 화면
- `Watch Alert`
  - 이상 감지 시 운전자에게 경고와 상세점검 진입 버튼을 제공하는 화면
- `AI Self Check`
  - 자가점검 질문과 센서 근거/원인 후보를 함께 보여주는 화면
- `Check Complete`
  - 자가점검 완료 후 결과 확인으로 이동하는 중간 화면
- `Result Guide`
  - 최종 원인, 권장 조치, 예상 비용, 근거 태그를 보여주는 결과 화면

추후 README에 실제 스크린샷 또는 GIF를 추가해 사용자 흐름을 더 직관적으로 소개할 예정입니다.

## 실행 방법

### 1. 패키지 설치

```bash
npm install
```

### 2. 환경 변수 설정

현재 프로젝트는 `.env` 파일을 사용합니다.

```env
VITE_USE_MOCK=true
```

- `true`
  - mock 텔레메트리와 mock 진단 데이터를 사용합니다.
- `false`
  - 실제 WebSocket 서버와 연결합니다.

실 API 연동 시에는 아래와 같은 추가 환경 변수가 필요할 수 있습니다.

```env
VITE_USE_MOCK=false
VITE_WS_URL=/ws
```

협업 시에는 `.env`를 GitHub에 직접 올리기보다, `.env.example` 형태로 예시 파일을 공유하고 각자 로컬에서 `.env`를 만드는 방식을 권장합니다.  
특히 `VITE_WS_URL` 값은 백엔드 배포 환경이나 로컬 실행 방식에 따라 달라질 수 있으므로, 실제 주소는 백엔드와 합의한 뒤 각자 설정하는 편이 안전합니다.

예시 파일은 [`.env.example`](/Users/heejiryu/Desktop/save-car-front/.env.example:1) 을 참고하면 됩니다.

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
│   ├── api/                  # WebSocket/STOMP 연결 로직
│   ├── components/
│   │   ├── cluster/          # 주행 계기판 UI
│   │   ├── common/           # 공통 버튼, 배지, 진행바
│   │   ├── dashboard/        # 메인/알림/점검/결과 화면
│   │   ├── diagnosis/        # 진단 근거, 원인 후보, 결과 카드
│   │   └── layout/           # 전체 레이아웃 프레임
│   ├── data/                 # mock 데이터
│   ├── hooks/                # 커스텀 훅
│   ├── store/                # Zustand 상태 관리
│   ├── types/                # 공통 타입 정의
│   ├── App.tsx               # 메인 앱 컴포넌트
│   ├── main.tsx              # 앱 엔트리 포인트
│   └── index.css             # 전역 스타일
├── .env
├── package.json
└── README.md
```

## 담당 역할

본 저장소 기준으로 프론트엔드에서 아래 역할을 담당합니다.

- 차량 대시보드 UI/UX 설계 및 구현
- 실시간 상태 표시를 위한 화면 구조 설계
- mock 데이터 기반 사용자 흐름 검증
- WebSocket 기반 백엔드 연동 준비
- 자가점검, 결과 안내, 후속 액션 화면 설계
- 향후 전체 내역 / 저장 / 예약 기능 확장 구조 마련

## 핵심 구현 포인트

- 상태 중심 화면 전환
  - `Zustand`를 사용해 차량 상태, 현재 화면, 진단 데이터, 자가점검 진행 상태를 한 곳에서 관리합니다.
- Mock와 실연동 분리
  - `VITE_USE_MOCK` 값을 기준으로 mock 스트림과 실제 WebSocket 연결을 분기해, UI 개발과 API 연동을 독립적으로 진행할 수 있게 했습니다.
- 실시간 통신 구조
  - `SockJS + STOMP` 기반 구독 구조를 사용해 경량 텔레메트리와 진단 데이터를 실시간 반영하도록 설계했습니다.
- 자가점검 흐름 제어
  - 운전 중 오조작을 막기 위해 P 기어 상태에서만 상세점검이 가능하도록 UX를 설계했습니다.
- 백엔드 재분석 확장 고려
  - 현재는 프론트 내부 mock 로직이 일부 포함되어 있지만, 자가점검 답변을 백엔드에 전달하고 재분석 결과를 다시 수신하는 구조로 확장할 계획입니다.
- 데이터 중심 결과 화면
  - 최종적으로는 `anomalyProbability` 및 원인 확률 값을 mock 하드코딩이 아닌 백엔드 응답 기반으로 일관되게 표현할 예정입니다.

## 협업 방식

- 프론트와 백엔드는 데이터 계약을 먼저 정의한 뒤 병렬로 작업합니다.
- 실시간 연동은 `WebSocket endpoint`, `subscribe topic`, `message payload`를 기준으로 협업합니다.
- 환경 변수는 `.env`를 직접 공유하기보다 예시 파일과 문서로 공유하는 방식을 우선합니다.
- mock 모드를 유지한 채 UI를 먼저 검증하고, 이후 실제 API 연동 테스트를 진행합니다.
- 자가점검 답변 전송, 재분석 결과 반영, 연결 실패 UI 등은 백엔드와 프론트가 함께 계약을 구체화하며 확장합니다.

예상 연동 포인트는 아래와 같습니다.

- 텔레메트리 수신
  - 속도, RPM, 기어 정보 구독
- 진단 결과 수신
  - 약 10초 주기로 진단 데이터 수신 예정
- 자가점검 답변 전송
  - 사용자 응답을 백엔드로 전달
- 재분석 결과 반영
  - 백엔드 재계산 결과를 UI에 즉시 반영

프론트에서 현재 기대하는 실시간 연동 계약은 아래와 같습니다.

### 1. WebSocket 연결 방식

- 프로토콜
  - `SockJS + STOMP`
- endpoint
  - `VITE_WS_URL` 또는 기본값 `/ws`
- subscribe topic
  - `/topic/telemetry/light`
  - `/topic/diagnosis`

### 2. Telemetry 메시지

- 목적
  - 메인 대시보드와 WATCH 화면에서 속도, RPM, 기어 정보를 실시간 표시
- 권장 주기
  - 0.5초 ~ 1초
- 기대 데이터 형식

```json
{
  "speed": 58,
  "rpm": 2310,
  "gear": "D"
}
```

- 필드 설명
  - `speed`: number
  - `rpm`: number
  - `gear`: `"P" | "R" | "N" | "D"`

### 3. Diagnosis 메시지

- 목적
  - 이상 감지 시 WATCH 화면 진입, 자가점검 문항 표시, 최종 결과 화면 구성
- 예상 주기
  - 약 10초 주기로 백엔드에서 프론트로 전달 예정
- 기대 데이터 형식

```json
{
  "status": "WATCH",
  "title": "냉각계통 이상",
  "anomalyProbability": 68,
  "message": "점진적 이상 징후가 감지되었습니다.",
  "evidence": [
    {
      "id": "coolant-temp",
      "label": "냉각수 온도 상승",
      "value": "103°C",
      "normalRange": "88°C ~ 96°C",
      "reason": "주행 부하 대비 냉각수 온도가 완만하게 상승하는 패턴이 반복되었습니다."
    }
  ],
  "causes": [
    {
      "id": "fan-motor",
      "name": "냉각팬 모터 이상",
      "probability": 66
    }
  ],
  "checklist": [
    {
      "id": "q1",
      "question": "정차 중에도 팬 소음이 평소보다 크게 들리나요?"
    }
  ],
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

- 필드 설명
  - `status`: `"NORMAL" | "WATCH"`
  - `title`: string
  - `anomalyProbability`: number
  - `message`: string
  - `evidence`: 센서 근거 목록
  - `causes`: 원인 후보 목록
  - `checklist`: 자가점검 질문 목록
  - `solution`: 최종 안내 정보

### 4. 자가점검 답변 재분석 연동 예정

- 프론트는 자가점검 질문에 대한 사용자 응답을 백엔드에 전달할 예정입니다.
- 백엔드는 응답을 반영해 원인 확률과 결과 내용을 재계산한 뒤, 갱신된 진단 결과를 다시 프론트로 내려주는 구조를 목표로 합니다.
- 전송 방식은 HTTP POST API 으로 할 예정입니다.

### 5. 협업 시 확인이 필요한 항목

- `VITE_WS_URL` 실제 값
- 진단 메시지 발행 주기와 조건
- 자가점검 답변 전송 방식
- 재분석 후 프론트에 다시 내려줄 payload 구조
- WebSocket 연결 실패, 재시도, 서버 미응답 시 처리 정책

### 6. 백엔드 연동 체크리스트

- `.env.example` 를 참고해 로컬 `.env` 파일 생성
- `VITE_USE_MOCK=false` 로 변경
- 백엔드에서 안내한 `VITE_WS_URL` 값 입력
- WebSocket endpoint 접속 가능 여부 확인
- `/topic/telemetry/light` 구독 시 텔레메트리 수신 확인
- `/topic/diagnosis` 구독 시 약 10초 주기 진단 메시지 수신 확인
- `status`, `anomalyProbability`, `evidence`, `causes`, `checklist`, `solution` 필드 누락 여부 확인
- P 기어 상태에서만 자가점검 진입 가능한지 확인
- 자가점검 응답 전송 후 재분석 결과가 다시 내려오는지 확인
- 연결 실패, 재연결, 무응답 상황에서 프론트 표시 정책 합의

## 향후 개선 사항

- 전체 내역 화면 구현
- 진단 저장 기능 구현
- 정비 예약 기능 구현
- 자가점검 응답 기반 백엔드 재분석 연동
- 진단 수치 하드코딩 제거 및 실데이터 기반 표시
- `VITE_WS_URL` 확정 후 개발/운영 환경 분리
- WebSocket 연결 실패 시 사용자용 에러 UI 추가
- 로딩 상태, 재연결 상태, 빈 데이터 상태에 대한 UX 보완
- `.env.example` 파일 추가 및 협업용 환경 변수 문서화
- README에 실제 화면 스크린샷/GIF 추가
