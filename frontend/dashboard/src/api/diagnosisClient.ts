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

<<<<<<< HEAD
=======
const useMock = import.meta.env.VITE_USE_MOCK === "true";
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
const apiBaseUrl = (
  import.meta.env.VITE_BACKEND_BASE_URL ||
  import.meta.env.VITE_API_BASE_URL ||
  `http://${window.location.hostname || "127.0.0.1"}:8080`
).replace(/\/$/, "");
<<<<<<< HEAD
=======

const buildApiUrl = (path: string) => `${apiBaseUrl}${path}`;
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

const buildApiUrl = (path: string) => `${apiBaseUrl}${path}`;

const toJson = async <T>(
  response: Response,
  actionLabel: string,
): Promise<T> => {
  if (!response.ok) {
    let message = `${actionLabel}에 실패했습니다. (${response.status})`;

    try {
      const errorBody = (await response.json()) as { message?: string };
<<<<<<< HEAD
      if (
        typeof errorBody.message === "string" &&
        errorBody.message.trim().length > 0
      ) {
        message = errorBody.message;
      }
    } catch {
      // Keep fallback error message.
=======
      if (typeof errorBody.message === "string" && errorBody.message.trim().length > 0) {
        message = errorBody.message;
      }
    } catch {
      // Ignore malformed error responses and keep the fallback message.
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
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

<<<<<<< HEAD
export const syncDiagnosisRecord = (_diagnosis: DiagnosisRecordDetail) => {};

export const fetchDiagnosisHistory = async (): Promise<DiagnosisRecordSummary[]> =>
  fetchWithJson<DiagnosisRecordSummary[]>("/api/diagnoses", "진단 이력 조회");

export const fetchDiagnosisDetail = async (
  diagnosisId: string,
): Promise<DiagnosisRecordDetail> =>
  fetchWithJson<DiagnosisRecordDetail>(
=======
export const syncDiagnosisRecord = (_diagnosis: DiagnosisRecordDetail) => {
  if (useMock) {
    // Mock mode is not used in the current integration flow.
  }
};

export const fetchDiagnosisHistory = async (): Promise<DiagnosisRecordSummary[]> => {
  if (useMock) {
    return [];
  }

  return fetchWithJson<DiagnosisRecordSummary[]>("/api/diagnoses", "진단 이력 조회");
};

export const fetchDiagnosisDetail = async (
  diagnosisId: string,
): Promise<DiagnosisRecordDetail> => {
  if (useMock) {
    throw new Error("Mock mode에서는 상세 진단 조회를 지원하지 않습니다.");
  }

  return fetchWithJson<DiagnosisRecordDetail>(
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    `/api/diagnoses/${diagnosisId}`,
    "진단 상세 조회",
  );
};

export const markDiagnosisReviewed = async (
  diagnosisId: string,
<<<<<<< HEAD
): Promise<DiagnosisRecordDetail> =>
  fetchWithJson<DiagnosisRecordDetail>(
=======
): Promise<DiagnosisRecordDetail> => {
  if (useMock) {
    throw new Error("Mock mode에서는 확인 완료 처리를 지원하지 않습니다.");
  }

  return fetchWithJson<DiagnosisRecordDetail>(
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    `/api/diagnoses/${diagnosisId}/review`,
    "진단 확인 상태 갱신",
    { method: "POST" },
  );
};

<<<<<<< HEAD
export const fetchPendingDiagnosisCount = async (): Promise<PendingDiagnosisCount> =>
  fetchWithJson<PendingDiagnosisCount>(
=======
export const fetchPendingDiagnosisCount = async (): Promise<PendingDiagnosisCount> => {
  if (useMock) {
    return { count: 0 };
  }

  return fetchWithJson<PendingDiagnosisCount>(
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    "/api/diagnoses/pending-count",
    "미확인 진단 개수 조회",
  );
};

<<<<<<< HEAD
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
=======
export const startManualDiagnosis = async (): Promise<ManualDiagnosisJob> => {
  if (useMock) {
    throw new Error("Mock mode에서는 수동 진단을 지원하지 않습니다.");
  }

  return fetchWithJson<ManualDiagnosisJob>(
    "/api/diagnoses/manual",
    "수동 진단 요청",
    { method: "POST" },
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
  );
};

export const startDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisStartPayload> => {
  if (useMock) {
    throw new Error("Mock mode에서는 상세 진단 세션 시작을 지원하지 않습니다.");
  }

  return fetchWithJson<DetailedDiagnosisStartPayload>(
    `/api/diagnoses/${diagnosisId}/detail/start`,
    "상세 진단 시작",
    { method: "POST" },
  );
};

export const fetchDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisSessionPayload> => {
  if (useMock) {
    throw new Error("Mock mode에서는 상세 진단 세션 조회를 지원하지 않습니다.");
  }

  return fetchWithJson<DetailedDiagnosisSessionPayload>(
    `/api/diagnoses/${diagnosisId}/detail`,
    "상세 진단 세션 조회",
  );
};

export const ensureDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisStartPayload | DetailedDiagnosisSessionPayload> => {
  if (useMock) {
    throw new Error("Mock mode에서는 상세 진단 세션을 지원하지 않습니다.");
  }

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
): Promise<DetailedDiagnosisAnswerPayload> => {
  if (useMock) {
    throw new Error("Mock mode에서는 상세 진단 답변 제출을 지원하지 않습니다.");
  }

  return fetchWithJson<DetailedDiagnosisAnswerPayload>(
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
};
