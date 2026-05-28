import { createMockManualDiagnosis, mockAutoDiagnosis } from "../data/mockDiagnosis";
import { scheduleMockManualDiagnosis } from "./websocketClient";
import type {
  DiagnosisRecordDetail,
  DiagnosisRecordSummary,
  ManualDiagnosisJob,
  PendingDiagnosisCount,
} from "../types/diagnosis";

const useMock = import.meta.env.VITE_USE_MOCK === "true";
const apiBaseUrl = (
  import.meta.env.VITE_BACKEND_BASE_URL ||
  import.meta.env.VITE_API_BASE_URL ||
  `http://${window.location.hostname || "127.0.0.1"}:8080`
).replace(/\/$/, "");

let mockHistory: DiagnosisRecordDetail[] = [];

const createSummary = (diagnosis: DiagnosisRecordDetail): DiagnosisRecordSummary => ({
  diagnosisId: diagnosis.diagnosisId,
  detectedAt: diagnosis.detectedAt,
  reviewed: diagnosis.reviewed,
  status: diagnosis.status,
  triggerType: diagnosis.triggerType,
  jobId: diagnosis.jobId,
  title: diagnosis.title,
  anomalyProbability: diagnosis.anomalyProbability,
  message: diagnosis.message,
  evidence: diagnosis.evidence,
  causes: diagnosis.causes,
  checklist: diagnosis.checklist,
  solution: diagnosis.solution,
});

const sortByDetectedAtDesc = (records: DiagnosisRecordDetail[]) =>
  [...records].sort(
    (left, right) => new Date(right.detectedAt).getTime() - new Date(left.detectedAt).getTime(),
  );

const buildApiUrl = (path: string) => `${apiBaseUrl}${path}`;

const toJson = async <T>(response: Response): Promise<T> => {
  if (!response.ok) {
    let message = `API request failed with status ${response.status}`;

    try {
      const errorBody = (await response.json()) as { message?: string };
      if (errorBody.message) {
        message = errorBody.message;
      }
    } catch {
      // fall back to the default status-based message
    }

    throw new Error(message);
  }

  return (await response.json()) as T;
};

export const syncDiagnosisRecord = (diagnosis: DiagnosisRecordDetail) => {
  if (!useMock) {
    return;
  }

  const existingIndex = mockHistory.findIndex((item) => item.diagnosisId === diagnosis.diagnosisId);
  if (existingIndex === -1) {
    mockHistory = sortByDetectedAtDesc([diagnosis, ...mockHistory]);
    return;
  }

  mockHistory = sortByDetectedAtDesc(
    mockHistory.map((item, index) => (index === existingIndex ? { ...item, ...diagnosis } : item)),
  );
};

export const fetchDiagnosisHistory = async (): Promise<DiagnosisRecordSummary[]> => {
  if (useMock) {
    return sortByDetectedAtDesc(mockHistory).map(createSummary);
  }

  return toJson<DiagnosisRecordSummary[]>(await fetch(buildApiUrl("/api/diagnoses")));
};

export const fetchDiagnosisDetail = async (diagnosisId: string): Promise<DiagnosisRecordDetail> => {
  if (useMock) {
    const diagnosis = mockHistory.find((item) => item.diagnosisId === diagnosisId);
    if (diagnosis) {
      return diagnosis;
    }

    if (diagnosisId === mockAutoDiagnosis.diagnosisId) {
      return mockAutoDiagnosis;
    }

    throw new Error("Diagnosis detail not found.");
  }

  return toJson<DiagnosisRecordDetail>(await fetch(buildApiUrl(`/api/diagnoses/${diagnosisId}`)));
};

export const markDiagnosisReviewed = async (diagnosisId: string): Promise<DiagnosisRecordDetail> => {
  if (useMock) {
    const diagnosis = mockHistory.find((item) => item.diagnosisId === diagnosisId);
    if (!diagnosis) {
      throw new Error("Diagnosis detail not found.");
    }

    const nextDiagnosis = {
      ...diagnosis,
      reviewed: true,
    };
    syncDiagnosisRecord(nextDiagnosis);
    return nextDiagnosis;
  }

  return toJson<DiagnosisRecordDetail>(
    await fetch(buildApiUrl(`/api/diagnoses/${diagnosisId}/review`), { method: "POST" }),
  );
};

export const fetchPendingDiagnosisCount = async (): Promise<PendingDiagnosisCount> => {
  if (useMock) {
    return {
      count: mockHistory.filter((item) => item.status === "WATCH" && !item.reviewed).length,
    };
  }

  return toJson<PendingDiagnosisCount>(await fetch(buildApiUrl("/api/diagnoses/pending-count")));
};

let mockManualRequestCount = 0;

export const startManualDiagnosis = async (): Promise<ManualDiagnosisJob> => {
  if (useMock) {
    mockManualRequestCount += 1;
    const jobId = `manual-job-${mockManualRequestCount}`;
    const nextStatus = mockManualRequestCount % 2 === 1 ? "NORMAL" : "WATCH";

    scheduleMockManualDiagnosis(createMockManualDiagnosis(jobId, nextStatus));

    return {
      jobId,
      status: "STARTED",
    };
  }

  return toJson<ManualDiagnosisJob>(
    await fetch(buildApiUrl("/api/diagnoses/manual"), {
      method: "POST",
    }),
  );
};
