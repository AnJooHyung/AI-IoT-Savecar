# Savecar - AI-IoT 기반 차량 상태 예측정비 시스템

차량 ECU 데이터를 AI가 분석해서 고장 전에 이상 징후를 찾고, GPT로 운전자가 이해할 수 있는 점검 가이드를 만들어 실시간 대시보드에 보여주는 시스템입니다. (캡스톤 디자인)

- 진행 기간: 2026.03 ~ 2026.06
- 팀 구성: Backend 2명, Frontend 1명, AI 2명
- 담당: Backend (백엔드 코드 대부분 작성, API 13개)
- 원본 저장소: [save-car-team/savecar](https://github.com/save-car-team/savecar)

## 기술 스택

| 구분 | 기술 |
|---|---|
| Backend | Java 21, Spring Boot 3, WebFlux(WebClient), WebSocket(STOMP) |
| AI 연동 | Python 오토인코더 모델, OpenAI API |
| Simulator | Python, FastAPI |
| Frontend | React, TypeScript, Vite |

## 구조

```
Simulator ──(10초 ECU 데이터)──▶ Backend ──▶ Python AI 워커 (이상 탐지)
                                   │
                                   ├──▶ OpenAI API (점검 가이드 생성)
                                   │
                                   └──(WebSocket)──▶ Dashboard
```

```
├── backend      # Spring Boot 백엔드 (담당)
├── simulator    # 차량 데이터 시뮬레이터 (FastAPI)
├── frontend     # 대시보드, 시나리오 제어 화면
├── ai-server    # AI 모델 설명
└── final_dataset.csv  # 시뮬레이터가 사용하는 정상 주행 기준 데이터
```

## 주요 기능

- **자동진단**: 10초 단위 ECU 데이터를 AI가 분석해서 `NORMAL / WATCH` 판정
- **WATCH 대응**: 이상이 감지되면 GPT가 원인 후보와 점검 방법을 쉽게 설명
- **수동진단**: 운전자가 냄새, 소음, 진동 같은 증상을 입력하면 원인과 대처법 안내
- **상세진단**: WATCH 이후 질문/답변으로 원인을 좁혀가는 흐름
- **실시간 대시보드**: 차량 상태와 진단 결과를 WebSocket으로 전송

## 내가 해결한 문제

**1. 진단할 때마다 AI 모델을 다시 불러와서 느려지는 문제**

백엔드가 진단 요청마다 Python 프로세스를 새로 실행하고 있었고, 그때마다 AI 모델을 처음부터 다시 불러오고 있었습니다. AI 결과가 GPT의 입력이라 AI → GPT 순서는 바꿀 수 없어서, 반복되는 모델 로딩을 없애기로 했습니다. AI를 별도 서버로 분리하는 방법도 있었지만 서버를 하나 더 관리해야 해서, Python 워커를 한 번만 실행해두고 stdin/stdout으로 JSON을 주고받는 방식을 선택했습니다.

- 워커가 응답하지 않을 때를 대비해 응답 20초, 시작 120초 타임아웃
- 통신 오류가 나면 워커를 재시작하고 한 번 더 시도

진단 응답 시간이 약 18초에서 15~16초로 줄었습니다.

**2. 자동진단 때문에 센서 데이터 수신이 늦어지는 문제**

데이터를 받는 요청이 자동진단(AI + GPT)까지 끝나야 응답하는 구조여서, 진단이 오래 걸리면 수신도 같이 밀렸습니다. 자동진단 전용 스레드 풀(스레드 1개, 대기열 64개)로 진단을 따로 처리하게 바꿔서 데이터 수신은 바로 응답하도록 했습니다. 동시에 여러 진단을 돌리면 GPT 비용과 AI 워커 부담이 커져서 한 번에 하나씩만 처리하게 했습니다.

GPT 호출에는 타임아웃(일반 60초, 수동진단 120초)을 걸고, 다시 시도하면 되는 오류(타임아웃, 5xx)는 502, 요청이 잘못된 오류(4xx)는 400으로 나눠서 프론트에서 상황에 맞게 안내할 수 있게 했습니다.

## 실행 방법

AI 모델 파일은 AI 팀 저장소에 있어서, 경로를 환경변수로 지정해야 합니다.

```bash
# Backend
cd backend
export GPT_API_KEY=OpenAI API 키
export SAVECAR_AI_PACKAGE_DIR=AI 패키지 경로
export SAVECAR_AI_MODEL_PATH=autoencoder_model.pth 경로
./gradlew bootRun

# Simulator (저장소 루트에서)
pip install -r simulator/requirements.txt
uvicorn simulator.app:app --port 8000

# Dashboard
cd frontend/dashboard
npm install
npm run dev
```
