import { describe, expect, it } from "vitest";
import {
  mapBackendStatus,
  type BackendDiagnosisResult,
  mapDiagnosisPushToDiagnosis,
  mapTelemetryMessageToTelemetry,
  type BackendDiagnosisPushMessage,
} from "./adapters";

const basePushPayload: BackendDiagnosisPushMessage = {
  telemetry: {
    vehicleId: "DIESEL-001",
    speedKmh: 48,
    rpm: 1850,
    gear: "Drive",
    receivedAt: "2026-05-15T05:00:00Z",
  },
  diagnosis: {
    vehicleId: "DIESEL-001",
    timestamp: "2026-05-15T05:00:00Z",
    status: "WATCH",
    anomalyScore: 0.72,
    thresholdExcess: 0.11,
    causeCandidates: [
      { code: "DPF_CLOGGING", label: "DPF 계통", confidence: 0.72 },
    ],
    confidence: 0.72,
    evidence: [
      { signalName: "coolantTempC", observedValue: 102, baselineValue: 92, deviation: 10 },
    ],
  },
  watchGuidance: {
    checklist: ["계기판 경고등이 켜졌나요?"],
    driverExplanation: "주의 상태입니다.",
    recommendedActions: ["가까운 정비소를 방문하세요."],
    estimatedCost: "점검 후 확인",
    finalSummary: "점검 권장",
  },
};

describe("adapters", () => {
  it("maps telemetry topic payload to dashboard telemetry", () => {
    expect(mapTelemetryMessageToTelemetry(basePushPayload.telemetry)).toEqual({
      speed: 48,
      rpm: 1850,
      gear: "D",
    });
  });

  it("keeps normal diagnosis status as dashboard normal", () => {
    const normalDiagnosis: BackendDiagnosisResult = {
      ...basePushPayload.diagnosis!,
      status: "NORMAL",
    };

    expect(mapBackendStatus(normalDiagnosis)).toBe("NORMAL");
  });

  it("creates dashboard diagnosis from watch payload", () => {
    const diagnosis = mapDiagnosisPushToDiagnosis(basePushPayload);

    expect(diagnosis).not.toBeNull();
    expect(diagnosis?.status).toBe("WATCH");
    expect(diagnosis?.title).toBe("DPF 계통");
    expect(diagnosis?.checklist[0]?.question).toBe("계기판 경고등이 켜졌나요?");
  });

  it("does not create dashboard diagnosis for normal payload", () => {
    const normalDiagnosis: BackendDiagnosisResult = {
      ...basePushPayload.diagnosis!,
      status: "NORMAL",
    };

    const payload: BackendDiagnosisPushMessage = {
      ...basePushPayload,
      diagnosis: normalDiagnosis,
    };

    expect(mapDiagnosisPushToDiagnosis(payload)).toBeNull();
  });
});
