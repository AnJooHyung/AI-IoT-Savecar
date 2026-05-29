# Backend

## Overview
`backend` is the Spring Boot service that connects simulator Track A / Track B input, local AI diagnosis, optional GPT guidance, and dashboard websocket delivery.

Current backend diagnosis policy:
- shared status enum is only `NORMAL | WATCH`
- Track B diagnosis is AI-driven
- backend does not use old rule-based `mean/max/delta` classification anymore
- backend only classifies two fault scenarios:
  - `EXHAUST_CATALYST_OVERHEAT`
  - `COOLING_DEGRADATION`
- automatic Track B diagnosis is processed asynchronously
- GPT guidance is used only for manual detailed diagnosis, not for automatic WATCH alerts

## Shared Dev Defaults
- simulator default base URL: `http://100.86.18.56:8000`
- backend default base URL: `http://100.86.18.56:8080`

## Track A
- `simulator -> POST /api/telemetry/light -> backend -> /topic/telemetry/light`
- Track A is not stored in DB
- backend immediately pushes lightweight telemetry to dashboard

## Track B
- `simulator -> POST /api/diagnosis/track-b/auto -> backend -> /topic/diagnosis`
- `POST /sensor/data` remains available as a compatibility alias
- Track B contract is the sequence-based `EcuWindow`
- one diagnosis window is `1-second x 10 samples`
- automatic and manual diagnosis reuse the same `EcuWindow` contract

`scenarioTag`, `faultScenarioId`, and `symptoms` can remain in the payload as metadata, but backend diagnosis does not trust them for final classification.

## Local AI Runtime
- default diagnosis mode: `python-local`
- backend does not require a separate FastAPI server
- Spring Boot launches `backend/python/ai_runner.py` as a local Python subprocess
- one 10-step AI feature window is sent per diagnosis request

Required config:
- `savecar.diagnosis.python-executable`
- `savecar.diagnosis.python-runner-path`
- `savecar.diagnosis.ai-package-dir`
- `savecar.diagnosis.model-path`

Required Python packages:
- `torch`
- `pandas`
- `numpy`

## AI Result Interpretation
The AI model is treated as:
- anomaly detector
- problem feature generator

The AI model returns:
- `is_anomaly`
- `problem_features`
- `window_error`
- `window_threshold`
- `feature_errors`
- `feature_thresholds`

Backend interpretation flow:
1. backend sends Track B `aiFeatures` window to the Python model
2. if AI indicates normal, backend returns `NORMAL`
3. if AI indicates anomaly, backend maps AI-returned features to one of two scenarios
4. automatic Track B requests immediately return and are processed on a backend diagnosis executor
5. if the request is a manual detailed diagnosis in `P` and final status is `WATCH`, backend asks GPT for structured guidance
6. backend pushes `DiagnosisResult + WatchGuidance` to dashboard

### Scenario Mapping
Common support features:
- `EngineCoolantTemperature`
- `EngineLoad`
- `EngineRPM`
- `Speed(OBD)`
- `IntakeAirTemperature`

Exhaust / catalyst overheat discriminators:
- `TimingAdvance`
- `TurboBoost`
- `FuelFlowRate/Hour`

Cooling degradation discriminator:
- `Voltage`

Backend classification principle:
- common features alone do not decide the scenario
- exhaust is selected only when exhaust discriminators are present
- cooling is selected only when voltage-related cooling discriminator is present

## Manual Diagnosis
- `dashboard -> POST /api/diagnoses/manual`
- response is immediate: `{ jobId, status: "STARTED" }`
- actual diagnosis result is delivered later by websocket

Manual diagnosis behavior:
- in `D/N/R`, backend waits for the next completed driving window
- in `P`, backend reuses the latest valid completed driving window
- if no valid recent driving window exists, backend returns `409 Conflict`

Simulator endpoint used for pinned/manual reuse:
- `GET /simulator/diagnosis-window/latest`

## GPT Policy
- GPT is not used for automatic WATCH alerts
- GPT is called only for `P`-state detailed diagnosis sessions started from an unreviewed `WATCH` history item
- GPT raw text is never forwarded directly
- dashboard receives only structured `WatchGuidance`

## P Detailed Diagnosis Session
When the dashboard opens an unreviewed `WATCH` item in `P`, backend can start a detailed diagnosis session.

Session flow:
1. backend loads the stored AI diagnosis context for the existing `diagnosisId`
2. backend computes initial ECU candidate probabilities and scenario probabilities
3. GPT is called once to generate `3-5` questions and answer-based ECU deltas
4. each answer updates ECU probabilities first, then backend recalculates scenario probabilities
5. after the last question, GPT is called once more to generate the final summary, recommended actions, and estimated cost
6. only after completion is the original history item marked `reviewed=true`

Important rules:
- AI candidate analysis is ECU-centric, not scenario-centric
- backend owns all score/probability calculation and session state
- GPT never decides `NORMAL/WATCH`
- GPT never updates frontend directly
- detailed diagnosis enriches the existing `diagnosisId`; it does not create a new history item
- when `savecar.gpt.mode=remote`, set `savecar.gpt.api-key` or `OPENAI_API_KEY`

## Main REST / WebSocket Endpoints

### REST
- `POST /api/telemetry/light`
- `POST /api/diagnosis/track-b/auto`
- `POST /sensor/data`
- `POST /api/diagnoses/manual`
- `GET /api/diagnoses`
- `GET /api/diagnoses/{diagnosisId}`
- `POST /api/diagnoses/{diagnosisId}/review`
- `GET /api/diagnoses/pending-count`
- `POST /api/diagnoses/{diagnosisId}/detail/start`
- `POST /api/diagnoses/{diagnosisId}/detail/answer`
- `GET /api/diagnoses/{diagnosisId}/detail`

### WebSocket
- `/topic/telemetry/light`
- `/topic/diagnosis`

## Important Classes
- `diagnosis/DefaultDiagnosisOrchestrationService`
  - Track B auto/manual orchestration
- `diagnosis/client/PythonProcessDiagnosisClient`
  - local Python AI subprocess caller and AI-result interpreter
- `gpt/DefaultGptEnrichmentService`
  - WATCH-only GPT trigger
- `websocket/DashboardDiagnosisMapper`
  - maps diagnosis result to dashboard payload
- `history/InMemoryDiagnosisHistoryService`
  - deduplication, cooldown, pending-count logic

## Run
```powershell
cd C:\Capstone\savecar\backend
$env:SAVECAR_DIAGNOSIS_MODE="python-local"
$env:SAVECAR_AI_PACKAGE_DIR="C:/Capstone/AI"
$env:SAVECAR_AI_MODEL_PATH="C:/Capstone/AI/autoencoder_model.pth"
$env:SAVECAR_DIAGNOSIS_PYTHON_EXECUTABLE="python"
.\gradlew.bat bootRun
```

## Test
```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test
```

If Windows file locking causes issues:
```powershell
cd C:\Capstone\savecar\backend
.\gradlew.bat test -PsavecarBuildDir=C:/Users/ajh02/AppData/Local/Temp/savecar-backend-test --no-daemon
```
