import type {
  ChecklistAnswer,
  DetailedDiagnosisAnswerPayload,
  DetailedDiagnosisSessionPayload,
  DetailedDiagnosisStartPayload,
  DiagnosisRecordDetail,
  DiagnosisRecordSummary,
  ManualDiagnosisJob,
  PendingDiagnosisCount,
} from "../types/diagnosis";

const apiBaseUrl = (
  import.meta.env.VITE_BACKEND_BASE_URL ||
  import.meta.env.VITE_API_BASE_URL ||
  `http://${window.location.hostname || "127.0.0.1"}:8080`
).replace(/\/$/, "");

const buildApiUrl = (path: string) => `${apiBaseUrl}${path}`;

const toJson = async <T>(
  response: Response,
  actionLabel: string,
): Promise<T> => {
  if (!response.ok) {
    let message = `${actionLabel}에 실패했습니다. (${response.status})`;

    try {
      const errorBody = (await response.json()) as { message?: string };
      if (
        typeof errorBody.message === "string" &&
        errorBody.message.trim().length > 0
      ) {
        message = errorBody.message;
      }
    } catch {
      // Keep fallback error message.
    }

    throw new Error(message);
  }

  return (await response.json()) as T;
};

const fetchWithJson = async <T>(
  path: string,
  actionLabel: string,
  init?: RequestInit,
): Promise<T> => toJson<T>(await fetch(buildApiUrl(path), init), actionLabel);

export const syncDiagnosisRecord = (_diagnosis: DiagnosisRecordDetail) => {};

export const fetchDiagnosisHistory = async (): Promise<DiagnosisRecordSummary[]> =>
  fetchWithJson<DiagnosisRecordSummary[]>("/api/diagnoses", "진단 이력 조회");

export const fetchDiagnosisDetail = async (
  diagnosisId: string,
): Promise<DiagnosisRecordDetail> =>
  fetchWithJson<DiagnosisRecordDetail>(
    `/api/diagnoses/${diagnosisId}`,
    "진단 상세 조회",
  );

export const markDiagnosisReviewed = async (
  diagnosisId: string,
): Promise<DiagnosisRecordDetail> =>
  fetchWithJson<DiagnosisRecordDetail>(
    `/api/diagnoses/${diagnosisId}/review`,
    "진단 확인 상태 갱신",
    { method: "POST" },
  );

export const fetchPendingDiagnosisCount = async (): Promise<PendingDiagnosisCount> =>
  fetchWithJson<PendingDiagnosisCount>(
    "/api/diagnoses/pending-count",
    "미확인 진단 개수 조회",
  );

export const startManualDiagnosis = async (): Promise<ManualDiagnosisJob> =>
  fetchWithJson<ManualDiagnosisJob>("/api/diagnoses/manual", "수동 진단 요청", {
    method: "POST",
  });

export const startDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisStartPayload> =>
  fetchWithJson<DetailedDiagnosisStartPayload>(
    `/api/diagnoses/${diagnosisId}/detail/start`,
    "상세 진단 시작",
    { method: "POST" },
  );

export const fetchDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisSessionPayload> =>
  fetchWithJson<DetailedDiagnosisSessionPayload>(
    `/api/diagnoses/${diagnosisId}/detail`,
    "상세 진단 세션 조회",
  );

export const ensureDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisStartPayload | DetailedDiagnosisSessionPayload> => {
  const response = await fetch(buildApiUrl(`/api/diagnoses/${diagnosisId}/detail/start`), {
    method: "POST",
  });

  if (response.ok) {
    return (await response.json()) as DetailedDiagnosisStartPayload;
  }

  if (response.status === 409) {
    return fetchDetailedDiagnosisSession(diagnosisId);
  }

  return toJson<DetailedDiagnosisStartPayload>(response, "상세 진단 시작");
};

export const answerDetailedDiagnosisQuestion = async (
  diagnosisId: string,
  payload: {
    sessionId: string;
    questionId: string;
    answer: ChecklistAnswer;
  },
): Promise<DetailedDiagnosisAnswerPayload> =>
  fetchWithJson<DetailedDiagnosisAnswerPayload>(
    `/api/diagnoses/${diagnosisId}/detail/answer`,
    "상세 진단 답변 제출",
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify(payload),
    },
  );
