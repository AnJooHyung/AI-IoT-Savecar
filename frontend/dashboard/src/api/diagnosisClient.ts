import type {
  ChecklistAnswer,
  DetailedDiagnosisAnswerPayload,
  DetailedDiagnosisSessionPayload,
  DetailedDiagnosisStartPayload,
  DiagnosisRecordDetail,
  DiagnosisRecordSummary,
  ManualDiagnosisErrorResponse,
  ManualDiagnosisResponse,
  PendingDiagnosisCount,
} from "../types/diagnosis";

const apiBaseUrl = (
  import.meta.env.VITE_BACKEND_BASE_URL ||
  import.meta.env.VITE_API_BASE_URL ||
  "https://geitonogamous-aprioristically-king.ngrok-free.dev"
).replace(/\/$/, "");

const buildApiUrl = (path: string) => `${apiBaseUrl}${path}`;

const withDefaultHeaders = (init?: RequestInit): RequestInit => {
  const headers = new Headers(init?.headers);
  headers.set("ngrok-skip-browser-warning", "true");

  return {
    ...init,
    headers,
  };
};

export class ManualDiagnosisApiError extends Error {
  code?: string;
  retryable?: boolean;

  constructor(message: string, code?: string, retryable?: boolean) {
    super(message);
    this.name = "ManualDiagnosisApiError";
    this.code = code;
    this.retryable = retryable;
  }
}

const toJson = async <T>(
  response: Response,
  actionLabel: string,
): Promise<T> => {
  if (!response.ok) {
    let message = `${actionLabel} failed. (${response.status})`;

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
): Promise<T> =>
  toJson<T>(await fetch(buildApiUrl(path), withDefaultHeaders(init)), actionLabel);

const wait = (ms: number) =>
  new Promise((resolve) => {
    window.setTimeout(resolve, ms);
  });

export const syncDiagnosisRecord = (_diagnosis: DiagnosisRecordDetail) => {};

export const fetchDiagnosisHistory = async (): Promise<DiagnosisRecordSummary[]> =>
  fetchWithJson<DiagnosisRecordSummary[]>("/api/diagnoses", "Fetch diagnosis history");

export const fetchDiagnosisDetail = async (
  diagnosisId: string,
): Promise<DiagnosisRecordDetail> =>
  fetchWithJson<DiagnosisRecordDetail>(
    `/api/diagnoses/${diagnosisId}`,
    "Fetch diagnosis detail",
  );

export const markDiagnosisReviewed = async (
  diagnosisId: string,
): Promise<DiagnosisRecordDetail> =>
  fetchWithJson<DiagnosisRecordDetail>(
    `/api/diagnoses/${diagnosisId}/review`,
    "Mark diagnosis reviewed",
    { method: "POST" },
  );

export const fetchPendingDiagnosisCount = async (): Promise<PendingDiagnosisCount> =>
  fetchWithJson<PendingDiagnosisCount>(
    "/api/diagnoses/pending-count",
    "Fetch pending diagnosis count",
  );

export const startManualDiagnosis = async (payload: {
  vehicleId: string;
  userSymptom: string;
}): Promise<ManualDiagnosisResponse> => {
  const response = await fetch(
    buildApiUrl("/api/diagnoses/manual"),
    withDefaultHeaders({
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify(payload),
    }),
  );

  if (response.ok) {
    return (await response.json()) as ManualDiagnosisResponse;
  }

  try {
    const errorBody =
      (await response.json()) as Partial<ManualDiagnosisErrorResponse>;
    throw new ManualDiagnosisApiError(
      errorBody.message?.trim() || `Start manual diagnosis failed. (${response.status})`,
      errorBody.code,
      errorBody.retryable,
    );
  } catch (error) {
    if (error instanceof ManualDiagnosisApiError) {
      throw error;
    }
    throw new ManualDiagnosisApiError(
      `Start manual diagnosis failed. (${response.status})`,
    );
  }
};

export const startDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisStartPayload> =>
  fetchWithJson<DetailedDiagnosisStartPayload>(
    `/api/diagnoses/${diagnosisId}/detail/start`,
    "Start detailed diagnosis",
    { method: "POST" },
  );

export const fetchDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisSessionPayload> =>
  fetchWithJson<DetailedDiagnosisSessionPayload>(
    `/api/diagnoses/${diagnosisId}/detail`,
    "Fetch detailed diagnosis session",
  );

export const ensureDetailedDiagnosisSession = async (
  diagnosisId: string,
): Promise<DetailedDiagnosisStartPayload | DetailedDiagnosisSessionPayload> => {
  let lastError: unknown;

  for (let attempt = 0; attempt < 5; attempt += 1) {
    const response = await fetch(
      buildApiUrl(`/api/diagnoses/${diagnosisId}/detail/start`),
      withDefaultHeaders({
        method: "POST",
      }),
    );

    if (response.ok) {
      return (await response.json()) as DetailedDiagnosisStartPayload;
    }

    if (response.status === 404) {
      lastError = new Error("Detailed diagnosis is not ready yet.");
      if (attempt < 4) {
        await wait(400 + attempt * 200);
        continue;
      }
    }

    if (response.status === 409 || response.status >= 500) {
      try {
        return await fetchDetailedDiagnosisSession(diagnosisId);
      } catch (error) {
        lastError = error;
        if (attempt < 4) {
          await wait(400 + attempt * 200);
          continue;
        }
      }
    }

    return toJson<DetailedDiagnosisStartPayload>(
      response,
      "Start detailed diagnosis",
    );
  }

  throw lastError instanceof Error
    ? lastError
    : new Error("Start detailed diagnosis failed.");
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
    "Submit detailed diagnosis answer",
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify(payload),
    },
  );
