# Simulator

## 역할
Python Simulator는 실제 차량 고장 데이터가 부족한 상황을 보완하기 위해 시나리오 기반 ECU/센서 데이터를 합성하는 서비스다.

## 책임과 비책임
- 책임
  - 기본 주행 상태용 Track A `VehicleTelemetry` 생성
  - 진단 분석용 Track B `EcuWindow` 생성
  - 시나리오 태그 기반 정상/이상 데이터 패턴 합성
- 비책임
  - 최종 차량 상태 판정
  - 외부 API/LLM 호출
  - 프론트엔드용 직접 렌더링 데이터 구성

## API 계약
### Track A 전송 계약
- 이름: `VehicleTelemetry`
- 방향: Simulator -> Backend
- 주기: 1초
- payload 개요
  - `vehicleId`
  - `timestamp`
  - `speedKph`
  - `rpm`
  - `engineLoad`
  - `coolantTempC`
  - `batteryVoltage`

### Track B 제공 계약
- 이름: `EcuWindow`
- 방향: Backend 요청 -> Simulator 응답
- 기준 단위: 10초 ECU/Node window
- payload 개요
  - `vehicleId`
  - `windowStart`
  - `windowEnd`
  - `ecuSignals`
  - `nodeSignals`
  - `scenarioTag`

Track A와 Track B는 서로 다른 목적의 데이터 흐름이며 하나의 endpoint나 payload 해석으로 섞지 않는다.

## 실행 명령
현재 단계는 구현 전 문서 기준 수립 단계다. 아래 명령은 placeholder다.

```powershell
cd simulator
# python -m venv .venv
# .venv\Scripts\Activate.ps1
# pip install -r requirements.txt
# python app.py
```

## 테스트 전략
- 정상 시나리오가 안정적인 `VehicleTelemetry`를 1초마다 생성하는지 검증한다.
- 이상 시나리오가 Track B `EcuWindow`에서 관측 가능한 편차를 포함하는지 검증한다.
- 각 시나리오가 시간축과 window 경계를 일관되게 유지하는지 검증한다.
- DPF 시나리오가 초기 범위에 포함되지 않는지 검증한다.
