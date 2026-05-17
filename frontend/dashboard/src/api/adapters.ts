import type { DiagnosisPayload, EvidenceItem } from "../types/diagnosis";
import type { LightTelemetry, VehicleStatus } from "../types/telemetry";

type BackendVehicleStatus = "NORMAL" | "WATCH";

export type BackendLightTelemetryMessage = {
  vehicleId: string;
  speedKmh: number | null;
  rpm: number | null;
  gear: string | null;
  receivedAt: string | null;
};

type BackendCauseCandidate = {
  code: string | null;
  label: string | null;
  confidence: number | null;
};

type BackendEvidenceItem = {
  signalName: string | null;
  observedValue: number | null;
  baselineValue: number | null;
  deviation: number | null;
};

export type BackendDiagnosisResult = {
  vehicleId: string;
  timestamp: string | null;
  status: BackendVehicleStatus;
  anomalyScore: number | null;
  thresholdExcess: number | null;
  causeCandidates: BackendCauseCandidate[] | null;
  confidence: number | null;
  evidence: BackendEvidenceItem[] | null;
};

export type BackendWatchGuidance = {
  checklist: string[] | null;
  driverExplanation: string | null;
  recommendedActions: string[] | null;
  estimatedCost: string | null;
  finalSummary: string | null;
};

export type BackendDiagnosisPushMessage = {
  telemetry: BackendLightTelemetryMessage | null;
  diagnosis: BackendDiagnosisResult | null;
  watchGuidance: BackendWatchGuidance | null;
};

const normalizeGear = (gear: string | null | undefined): LightTelemetry["gear"] => {
  if (!gear) return "P";
  const upper = gear.toUpperCase();
  if (upper.startsWith("R")) return "R";
  if (upper.startsWith("N")) return "N";
  if (upper.startsWith("D")) return "D";
  return "P";
};

const normalizeStatus = (status: BackendVehicleStatus | null | undefined): VehicleStatus =>
  status === "WATCH" ? "WATCH" : "NORMAL";

const toPercent = (value: number | null | undefined, fallback: number) => {
  if (value == null || Number.isNaN(value)) {
    return fallback;
  }

  if (value > 0 && value <= 1) {
    return Math.round(value * 100);
  }

  return Math.round(value);
};

const titleFromCode = (code: string | null | undefined) => {
  if (!code) return "차량 상태 점검";
  if (code.includes("DPF")) return "DPF 계통";
  if (code.includes("COOL")) return "냉각계통";
  if (code.includes("TURBO")) return "터보 계통";
  if (code.includes("VOLT")) return "전압 계통";
  if (code.includes("CAT")) return "배기 계통";
  return code.split("_").join(" ");
};

const buildChecklist = (guidance: BackendWatchGuidance | null) => {
  const fallback = [
    "계기판 경고등이나 평소와 다른 반응이 있었나요?",
    "주행 중 출력 저하 또는 진동이 느껴졌나요?",
    "정차 후 냄새, 소음, 열감이 평소보다 크게 느껴졌나요?",
  ];

  const items = guidance?.checklist?.filter(Boolean) ?? fallback;
  return items.slice(0, 3).map((question, index) => ({
    id: `q${index + 1}`,
    question,
  }));
};

const buildEvidence = (evidence: BackendEvidenceItem[] | null | undefined): EvidenceItem[] => {
  const items = evidence ?? [];

  if (items.length === 0) {
    return [
      {
        id: "pending-evidence",
        label: "증거 데이터",
        value: "수집 대기",
        reason: "백엔드 진단 결과는 도착했지만 상세 증거 항목은 아직 없습니다.",
      },
    ];
  }

  return items.slice(0, 4).map((item, index) => ({
    id: item.signalName || `evidence-${index + 1}`,
    label: item.signalName || `신호 ${index + 1}`,
    value: item.observedValue == null ? "N/A" : String(item.observedValue),
    normalRange:
      item.baselineValue == null ? undefined : `기준 ${item.baselineValue}`,
    reason:
      item.deviation == null
        ? "진단 판단에 사용된 신호입니다."
        : `기준 대비 편차 ${item.deviation}`,
  }));
};

const buildCauses = (diagnosis: BackendDiagnosisResult): DiagnosisPayload["causes"] => {
  const candidates = diagnosis.causeCandidates ?? [];

  if (candidates.length === 0) {
    return [
      { id: "watch-primary", name: "추가 센서 점검 필요", probability: toPercent(diagnosis.confidence, 65) },
      { id: "watch-follow-1", name: "연관 계통 점검", probability: 23 },
      { id: "watch-follow-2", name: "정비소 상세 확인", probability: 12 },
    ];
  }

  const mapped = candidates.slice(0, 3).map((cause, index) => ({
    id: cause.code || `cause-${index + 1}`,
    name: cause.label || titleFromCode(cause.code),
    probability: Math.max(1, toPercent(cause.confidence, 50 - index * 10)),
  }));

  while (mapped.length < 3) {
    mapped.push({
      id: `follow-up-${mapped.length + 1}`,
      name: mapped.length === 1 ? "연관 계통 점검" : "정비소 상세 확인",
      probability: mapped.length === 1 ? 22 : 11,
    });
  }

  return mapped;
};

export const mapTelemetryMessageToTelemetry = (
  telemetry: BackendLightTelemetryMessage | null,
): LightTelemetry => ({
  speed: telemetry?.speedKmh ?? 0,
  rpm: telemetry?.rpm ?? 820,
  gear: normalizeGear(telemetry?.gear),
});

export const mapBackendStatus = (
  diagnosis: BackendDiagnosisResult | null | undefined,
): VehicleStatus => normalizeStatus(diagnosis?.status);

export const mapDiagnosisPushToDiagnosis = (
  payload: BackendDiagnosisPushMessage,
): DiagnosisPayload | null => {
  const diagnosis = payload.diagnosis;
  if (!diagnosis || normalizeStatus(diagnosis.status) === "NORMAL") {
    return null;
  }

  const causes = buildCauses(diagnosis);
  const evidence = buildEvidence(diagnosis.evidence);
  const primaryCause = causes[0]?.name ?? "추가 점검 필요";
  const probability = toPercent(diagnosis.confidence ?? diagnosis.anomalyScore, causes[0]?.probability ?? 65);
  const recommendedActions = payload.watchGuidance?.recommendedActions?.filter(Boolean) ?? [];
  const maintenanceAdvice = recommendedActions[0] || "정비소 상세 점검을 권장합니다.";
  const driverExplanation =
    payload.watchGuidance?.driverExplanation ||
    payload.watchGuidance?.finalSummary ||
    "백엔드에서 주의 상태를 반환했습니다.";

  return {
    status: "WATCH",
    title: primaryCause,
    anomalyProbability: probability,
    message: driverExplanation,
    evidence,
    causes,
    checklist: buildChecklist(payload.watchGuidance),
    solution: {
      primaryCause,
      probability,
      drivingAdvice: driverExplanation,
      maintenanceAdvice,
      recommendedInspection: maintenanceAdvice,
      estimatedCost: payload.watchGuidance?.estimatedCost || "점검 후 확인",
      evidenceTags: evidence.map((item) => item.label),
    },
  };
};
