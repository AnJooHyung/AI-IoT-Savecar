# Simulator

Run:

```bash
uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

Optional backend target:

```bash
BACKEND_SENSOR_DATA_URL=http://localhost:8080/sensor/data uvicorn simulator.app:app --host 0.0.0.0 --port 8000 --reload
```

Debug endpoints:

- `GET /health`
- `GET /control/latest`
- `GET /simulator/driving-state`
- `GET /simulator/buffer-status`

Sampling behavior:

- `scenarioActive=true` and non-`NORMAL` scenario only
- 1 second sample interval
- 10 sample snapshot window
- repeated `POST /sensor/data` send while scenario remains active
- send failures are logged and do not stop the simulator

CSV mapping confirmed from `final_dataset.csv`:

- Used directly: `EngineRPM(RPM)`, `Speed(OBD)(KM/h)`, `EngineLoad(%)`, `EngineCoolantTemperature(°C)`, `IntakeAirTemperature(°C)`, `FuelFlowRate/Hour(l/hr)`, `ThrottlePosition(Manifold)(%)`, `IntakeManifoldPressure(psi)`
- Missing in CSV, derived internally for simulator-only sensor generation: `EGRCommanded(%)`, `EGRError(%)`, `ExhaustPressureBank1(psi)`, `DPFBank1DeltaPressure(psi)`, `DPFBank1InletTemperature(°C)`, `MassAirFlowRate`, `AcceleratorPedalPositionD(%)`
