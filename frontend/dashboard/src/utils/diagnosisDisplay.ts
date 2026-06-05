export const normalizeDiagnosisLabel = (value: string) => {
  const normalized = value.trim();
  if (!normalized) {
    return normalized;
  }

  return normalized.replace(/배기-촉매-과열/g, "배기/촉매 과열");
};

export const formatSeverityLabel = (score: number | undefined | null) => {
  const numeric = score ?? 0;

  if (numeric >= 70) {
    return "상";
  }
  if (numeric >= 40) {
    return "중";
  }
  return "하";
};

export const withAiPredictedPrefix = (value: string) =>
  value.startsWith("AI 예측 ") ? value : `AI 예측 ${value}`;
