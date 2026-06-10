import { AnimatePresence, motion, type Transition } from 'framer-motion';
import { useEffect, useMemo, useRef, useState } from 'react';
import {
  ManualDiagnosisApiError,
  answerDetailedDiagnosisQuestion,
  ensureDetailedDiagnosisSession,
  fetchDiagnosisDetail,
  fetchDiagnosisHistory,
  fetchPendingDiagnosisCount,
  markDiagnosisReviewed,
  startManualDiagnosis,
  syncDiagnosisRecord,
} from './api/diagnosisClient';
import { initializeWebsocketClient } from './api/websocketClient';
import { ConnectionErrorPanel } from './components/common/ConnectionErrorPanel';
import { LoadingOverlay } from './components/common/LoadingOverlay';
import { CheckCompleteScreen } from './components/dashboard/CheckCompleteScreen';
import { DiagnosisHistoryScreen } from './components/dashboard/DiagnosisHistoryScreen';
import { MainDashboardScreen } from './components/dashboard/MainDashboardScreen';
import { ManualDiagnosisModal } from './components/dashboard/ManualDiagnosisModal';
import { ManualResultGuideScreen } from './components/dashboard/ManualResultGuideScreen';
import { ResultGuideScreen } from './components/dashboard/ResultGuideScreen';
import { SelfCheckScreen } from './components/dashboard/SelfCheckScreen';
import { WatchAlertScreen } from './components/dashboard/WatchAlertScreen';
import { HeaderBar } from './components/layout/HeaderBar';
import { IviFrame } from './components/layout/IviFrame';
import { useDashboardStore } from './store/dashboardStore';
import type {
  CauseCandidate,
  ChecklistAnswer,
  DetailedDiagnosisAnswerPayload,
  DetailedDiagnosisCandidate,
  DetailedDiagnosisFinalResult,
  DetailedDiagnosisSessionPayload,
  DetailedDiagnosisStartPayload,
  DiagnosisRecordDetail,
  DiagnosisRecordSummary,
  EvidenceItem,
  ManualDiagnosisResponse,
  ManualDiagnosisViewModel,
  SolutionGuide,
} from './types/diagnosis';
import type { ConnectionStatus } from './types/telemetry';

type SpeechRecognitionResultLike = {
  transcript: string;
};

type SpeechRecognitionEventLike = Event & {
  results: {
    length: number;
    [index: number]: {
      length: number;
      [resultIndex: number]: SpeechRecognitionResultLike;
    };
  };
};

type SpeechRecognitionLike = {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  start: () => void;
  stop: () => void;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: ((event: Event) => void) | null;
  onend: (() => void) | null;
};

type SpeechRecognitionCtor = new () => SpeechRecognitionLike;

type LocalManualHistoryEntry = {
  summary: DiagnosisRecordSummary;
  detail: ManualDiagnosisViewModel;
};

declare global {
  interface Window {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  }
}

const screenMotion: {
  initial: { opacity: number; y: number };
  animate: { opacity: number; y: number };
  exit: { opacity: number; y: number };
  transition: Transition;
} = {
  initial: { opacity: 0, y: 18 },
  animate: { opacity: 1, y: 0 },
  exit: { opacity: 0, y: -16 },
  transition: { duration: 0.35, ease: 'easeOut' },
};

const toEvidenceFromEcuCandidates = (
  ecuCandidates: DetailedDiagnosisCandidate[],
): EvidenceItem[] =>
  ecuCandidates.map((candidate, index) => ({
    id: candidate.code,
    label: candidate.label,
    value: `${candidate.rank ?? index + 1}위`,
    reason: candidate.reason ?? undefined,
  }));

const normalizeDiagnosisLabel = (value: string) => {
  const normalized = value.trim();
  if (!normalized) {
    return normalized;
  }

  return normalized.replace(/배기-촉매-과열/g, '배기/촉매 과열');
};

const toCauseCandidates = (scenarioCandidates: DetailedDiagnosisCandidate[]) =>
  scenarioCandidates.map((candidate, index) => ({
    id: candidate.code,
    name: normalizeDiagnosisLabel(candidate.label),
    score: candidate.score,
    rank: candidate.rank ?? index + 1,
    priorityScore: candidate.priorityScore ?? Math.round(candidate.score),
    severityScore: candidate.severityScore ?? Math.round(candidate.score),
    suspicionScore: candidate.suspicionScore ?? Math.round(candidate.score),
    reason: candidate.reason ?? undefined,
    evidence: [],
    checkItems: candidate.checkItems ?? [],
  }));

const findPrimaryScenarioCandidate = (
  scenarioCandidates: DetailedDiagnosisCandidate[],
  primaryScenarioCode: string,
) => {
  const normalizedPrimary = primaryScenarioCode
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, "");

  return (
  scenarioCandidates.find(
    (candidate) =>
      candidate.code.trim().toUpperCase().replace(/[^A-Z0-9]/g, "") ===
      normalizedPrimary,
  ) ?? scenarioCandidates[0]
  );
};

const toSolutionFromDetailResult = (
  baseSolution: SolutionGuide,
  finalResult: DetailedDiagnosisFinalResult | null,
  scenarioCandidates: DetailedDiagnosisCandidate[],
  ecuCandidates: DetailedDiagnosisCandidate[],
): SolutionGuide => {
  const primaryScenario = scenarioCandidates[0];

  if (!finalResult) {
    return {
      ...baseSolution,
      primaryCause: normalizeDiagnosisLabel(
        primaryScenario?.label ?? baseSolution.primaryCause,
      ),
      headlineScore:
        primaryScenario?.severityScore ??
        primaryScenario?.score ??
        baseSolution.headlineScore,
      inspectionItems: primaryScenario?.checkItems?.length
        ? primaryScenario.checkItems
        : baseSolution.inspectionItems,
      evidenceTags:
        scenarioCandidates.length > 0
          ? scenarioCandidates.slice(0, 3).map((candidate) => candidate.label)
          : baseSolution.evidenceTags,
    };
  }

  return {
    primaryCause: normalizeDiagnosisLabel(
      finalResult.finalScenarioLabel ??
        primaryScenario?.label ??
        baseSolution.primaryCause,
    ),
    headlineScore:
      primaryScenario?.severityScore ??
      primaryScenario?.score ??
      baseSolution.headlineScore,
    drivingAdvice: finalResult.driverExplanation,
    maintenanceAdvice:
      finalResult.driverExplanation || baseSolution.maintenanceAdvice,
    recommendedInspection:
      primaryScenario?.checkItems?.join(' / ') ||
      baseSolution.recommendedInspection,
    estimatedCost: finalResult.estimatedCost || baseSolution.estimatedCost,
    actionItems:
      finalResult.recommendedActions.length > 0
        ? finalResult.recommendedActions
        : baseSolution.actionItems,
    inspectionItems: primaryScenario?.checkItems?.length
      ? primaryScenario.checkItems
      : baseSolution.inspectionItems,
    evidenceTags:
      scenarioCandidates.length > 0
        ? scenarioCandidates.slice(0, 3).map((candidate) => candidate.label)
        : ecuCandidates.slice(0, 3).map((candidate) => candidate.label),
  };
};

const requestMicrophoneAccess = async () => {
  if (
    typeof navigator === 'undefined' ||
    !navigator.mediaDevices ||
    !navigator.mediaDevices.getUserMedia
  ) {
    return true;
  }

  const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
  stream.getTracks().forEach((track) => track.stop());
  return true;
};

const retryAsync = async <T,>(
  task: () => Promise<T>,
  attempts: number,
  delayMs: number,
): Promise<T> => {
  let lastError: unknown;

  for (let attempt = 0; attempt < attempts; attempt += 1) {
    try {
      return await task();
    } catch (error) {
      lastError = error;
      if (attempt < attempts - 1) {
        await new Promise((resolve) => window.setTimeout(resolve, delayMs));
      }
    }
  }

  throw lastError instanceof Error
    ? lastError
    : new Error('요청을 다시 시도했지만 처리하지 못했습니다.');
};

const applyDetailedViewToDiagnosis = (
  diagnosis: DiagnosisRecordDetail,
  payload:
    | DetailedDiagnosisStartPayload
    | DetailedDiagnosisSessionPayload
    | DetailedDiagnosisAnswerPayload,
): DiagnosisRecordDetail => {
  const primaryScenario = findPrimaryScenarioCandidate(
    payload.scenarioCandidates,
    payload.primaryScenarioCode,
  );
  const finalResult = 'finalResult' in payload ? payload.finalResult : null;

  return {
    ...diagnosis,
    title: normalizeDiagnosisLabel(
      payload.primaryScenarioLabel ?? primaryScenario?.label ?? diagnosis.title,
    ),
    anomalyProbability: Math.round(
      primaryScenario?.severityScore ??
        primaryScenario?.score ??
        diagnosis.anomalyProbability,
    ),
    message: finalResult?.finalSummary ?? diagnosis.message,
    evidence: toEvidenceFromEcuCandidates(payload.ecuCandidates),
    causes: toCauseCandidates(payload.scenarioCandidates),
    checklist:
      payload.questions.length > 0
        ? payload.questions.map((question) => ({
            id: question.id,
            question: question.text,
          }))
        : diagnosis.checklist,
    solution: toSolutionFromDetailResult(
      diagnosis.solution,
      finalResult,
      payload.scenarioCandidates,
      payload.ecuCandidates,
    ),
  };
};

const toDetailRecord = (
  diagnosis: DiagnosisRecordDetail | DiagnosisRecordSummary,
): DiagnosisRecordDetail => ({
  ...diagnosis,
});

const toManualDiagnosisViewModel = (
  response: ManualDiagnosisResponse,
): ManualDiagnosisViewModel => {
  const rankedCauses = response.rankedCauses.map((cause, index) => {
    const displayName = normalizeDiagnosisLabel(
      cause.name ||
        (cause as CauseCandidate & { label?: string; code?: string }).label ||
        (cause as CauseCandidate & { code?: string }).code ||
        '원인 미상',
    );

    return {
      ...cause,
      id: cause.id || `${displayName}-${index}`,
      name: displayName,
      rank: cause.rank ?? index + 1,
      score:
        cause.score ??
        cause.priorityScore ??
        cause.severityScore ??
        cause.suspicionScore ??
        0,
      checkItems: cause.checkItems ?? [],
      evidence: cause.evidence ?? [],
    };
  });

  return {
    title: '수동진단 결과',
    summary: response.summary,
    userSymptom: response.userSymptom,
    rankedCauses,
    actionGuide: response.actionGuide,
    disclaimer: response.disclaimer,
    needRepairShop: response.needRepairShop,
  };
};

const toManualDiagnosisHistoryEntry = (
  result: ManualDiagnosisViewModel,
): LocalManualHistoryEntry => {
  const detectedAt = new Date().toISOString();
  const diagnosisId = `manual-${Date.now()}`;

  return {
    detail: result,
    summary: {
      diagnosisId,
      detectedAt,
      reviewed: true,
      status: 'NORMAL',
      triggerType: 'MANUAL',
      title: result.title,
      anomalyProbability: 0,
      message: result.summary,
      evidence: [],
      causes: result.rankedCauses,
      checklist: [],
      solution: {
        primaryCause: result.rankedCauses[0]?.name ?? '원인 미상',
        headlineScore: result.rankedCauses[0]?.score ?? 0,
        drivingAdvice: result.summary,
        maintenanceAdvice: result.actionGuide.join(' / '),
        recommendedInspection: result.rankedCauses
          .flatMap((cause) => cause.checkItems ?? [])
          .join(' / '),
        estimatedCost: '정비소 상담이 필요할 수 있습니다.',
        evidenceTags: [],
        actionItems: result.actionGuide,
        inspectionItems: result.rankedCauses.flatMap(
          (cause) => cause.checkItems ?? [],
        ),
      },
    },
  };
};

function App() {
  const [notice, setNotice] = useState<string | null>(null);
  const [connectionStatus, setConnectionStatus] =
    useState<ConnectionStatus>('connecting');
  const [connectionError, setConnectionError] = useState<string | null>(null);
  const [loadingMessage, setLoadingMessage] = useState<string | null>(null);
  const [localManualHistory, setLocalManualHistory] = useState<
    LocalManualHistoryEntry[]
  >([]);
  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);
  const silenceTimerRef = useRef<number | null>(null);

  const {
    vehicleStatus,
    screen,
    telemetry,
    activeDiagnosis,
    pendingWatchDiagnosis,
    diagnosisHistory,
    selectedHistoryDiagnosisId,
    selectedHistoryDiagnosis,
    pendingCount,
    currentQuestionIndex,
    historyLoading,
    manualDiagnosis,
    manualDiagnosisResult,
    updateTelemetry,
    receiveDiagnosis,
    setDiagnosisHistory,
    setActiveDiagnosis,
    setSelectedHistoryDiagnosis,
    setSelectedHistoryDiagnosisId,
    setDetailSessionId,
    setPendingCount,
    setCurrentQuestionIndex,
    setHistoryLoading,
    openManualDiagnosisInput,
    closeManualDiagnosisInput,
    setManualDiagnosisDraftText,
    setManualDiagnosisTranscript,
    setManualDiagnosisListening,
    startManualDiagnosisSubmit,
    failManualDiagnosis,
    completeManualDiagnosis,
    clearManualDiagnosis,
    openHistory,
    closeHistory,
    startSelfCheck,
    answerQuestion,
    showResult,
    dismissWatch,
    resetToMain,
    markDiagnosisReviewedLocally,
  } = useDashboardStore();

  const speechSupported =
    typeof window !== 'undefined' &&
    (!!window.SpeechRecognition || !!window.webkitSpeechRecognition);

  const clearSilenceTimer = () => {
    if (silenceTimerRef.current !== null) {
      window.clearTimeout(silenceTimerRef.current);
      silenceTimerRef.current = null;
    }
  };

  const scheduleSilenceStop = () => {
    clearSilenceTimer();
    silenceTimerRef.current = window.setTimeout(() => {
      recognitionRef.current?.stop();
      setManualDiagnosisListening(false);
    }, 3000);
  };

  useEffect(() => {
    if (!speechSupported) {
      return;
    }

    const RecognitionCtor =
      window.SpeechRecognition ?? window.webkitSpeechRecognition;
    if (!RecognitionCtor) {
      return;
    }

    const recognition = new RecognitionCtor();
    recognition.lang = 'ko-KR';
    recognition.interimResults = true;
    recognition.continuous = false;
    recognition.onresult = (event) => {
      const transcript = Array.from({ length: event.results.length })
        .map((_, index) => event.results[index]?.[0]?.transcript ?? '')
        .join(' ')
        .trim();
      setManualDiagnosisTranscript(transcript);
      setManualDiagnosisDraftText(transcript);
      scheduleSilenceStop();
    };
    recognition.onerror = () => {
      clearSilenceTimer();
      setManualDiagnosisListening(false);
      setNotice('음성 인식을 완료하지 못했습니다. 다시 시도해 주세요.');
    };
    recognition.onend = () => {
      clearSilenceTimer();
      setManualDiagnosisListening(false);
    };
    recognitionRef.current = recognition;

    return () => {
      clearSilenceTimer();
      recognition.stop();
      recognitionRef.current = null;
    };
  }, [
    setManualDiagnosisDraftText,
    setManualDiagnosisListening,
    setManualDiagnosisTranscript,
    speechSupported,
  ]);

  const refreshPendingCount = async () => {
    const pending = await fetchPendingDiagnosisCount();
    setPendingCount(pending.count);
  };

  const reviewDiagnosisIfNeeded = async (
    diagnosisId: string,
    reviewed: boolean,
  ) => {
    if (reviewed) {
      return;
    }

    const nextDiagnosis = await markDiagnosisReviewed(diagnosisId);
    syncDiagnosisRecord(nextDiagnosis);
    markDiagnosisReviewedLocally(diagnosisId);
    await refreshPendingCount();
  };

  const resolveDiagnosisBase = (
    diagnosisId: string,
  ): DiagnosisRecordDetail | null => {
    const currentState = useDashboardStore.getState();

    if (currentState.activeDiagnosis?.diagnosisId === diagnosisId) {
      return currentState.activeDiagnosis;
    }
    if (currentState.pendingWatchDiagnosis?.diagnosisId === diagnosisId) {
      return currentState.pendingWatchDiagnosis;
    }
    if (currentState.selectedHistoryDiagnosis?.diagnosisId === diagnosisId) {
      return currentState.selectedHistoryDiagnosis;
    }

    const summary = currentState.diagnosisHistory.find(
      (item) => item.diagnosisId === diagnosisId,
    );

    return summary ? toDetailRecord(summary) : null;
  };

  const prepareDetailedDiagnosisSession = async (diagnosisId: string) => {
    const session = await ensureDetailedDiagnosisSession(diagnosisId);
    setDetailSessionId(session.sessionId);
    clearManualDiagnosis();

    const baseDiagnosis =
      resolveDiagnosisBase(diagnosisId) ??
      toDetailRecord(await fetchDiagnosisDetail(diagnosisId));
    const enrichedDetail = applyDetailedViewToDiagnosis(baseDiagnosis, session);
    setSelectedHistoryDiagnosisId(diagnosisId);
    setSelectedHistoryDiagnosis(enrichedDetail);
    setActiveDiagnosis(enrichedDetail);
    setCurrentQuestionIndex(Math.max(0, session.questionIndex - 1));
    startSelfCheck();
  };

  const handleDetailedDiagnosisAnswer = async (
    questionId: string,
    answer: ChecklistAnswer,
  ) => {
    const currentState = useDashboardStore.getState();
    const diagnosis = currentState.activeDiagnosis;
    if (!diagnosis) {
      return;
    }

    let sessionId = currentState.detailSessionId;
    if (!sessionId) {
      const session = await ensureDetailedDiagnosisSession(
        diagnosis.diagnosisId,
      );
      sessionId = session.sessionId;
      setDetailSessionId(sessionId);
    }

    const answerPayload = await answerDetailedDiagnosisQuestion(
      diagnosis.diagnosisId,
      {
        sessionId,
        questionId,
        answer,
      },
    );
    setDetailSessionId(answerPayload.sessionId);

    const enrichedDetail = applyDetailedViewToDiagnosis(
      diagnosis,
      answerPayload,
    );
    setActiveDiagnosis(enrichedDetail);
    if (selectedHistoryDiagnosisId === diagnosis.diagnosisId) {
      setSelectedHistoryDiagnosis(enrichedDetail);
    }

    answerQuestion(questionId, answer);

    if (answerPayload.reviewed) {
      markDiagnosisReviewedLocally(diagnosis.diagnosisId);
      await refreshPendingCount();
    }
  };

  const handleSubmitManualDiagnosis = async () => {
    const userSymptom = manualDiagnosis.draftText.trim();
    if (!userSymptom) {
      setNotice('증상을 입력해 주세요.');
      return;
    }

    startManualDiagnosisSubmit();
    setLoadingMessage('진단 결과를 생성하는 중입니다.');

    try {
      const response = await startManualDiagnosis({
        vehicleId: activeDiagnosis?.jobId ?? 'DIESEL-001',
        userSymptom,
      });
      const manualResult = toManualDiagnosisViewModel(response);
      const manualHistoryEntry = toManualDiagnosisHistoryEntry(manualResult);
      setActiveDiagnosis(null);
      setSelectedHistoryDiagnosis(null);
      setSelectedHistoryDiagnosisId(null);
      setLocalManualHistory((current) => [
        manualHistoryEntry,
        ...current.filter(
          (entry) =>
            entry.summary.diagnosisId !== manualHistoryEntry.summary.diagnosisId,
        ),
      ]);
      completeManualDiagnosis(manualResult);
      showResult();
    } catch (error) {
      const message =
        error instanceof ManualDiagnosisApiError || error instanceof Error
          ? error.message
          : '진단 결과를 생성하지 못했습니다.';
      failManualDiagnosis(message);
      setNotice(message);
    } finally {
      setLoadingMessage(null);
    }
  };

  const openDiagnosisHistory = async () => {
    openHistory();
    setHistoryLoading(true);
    setLoadingMessage('진단 이력을 불러오는 중입니다.');

    try {
      const history = await fetchDiagnosisHistory();
      const filteredHistory = history.filter(
        (item) => item.triggerType !== 'AUTO' || item.status !== 'NORMAL',
      );
      const mergedHistory = [
        ...localManualHistory.map((entry) => entry.summary),
        ...filteredHistory.filter(
          (item) =>
            !localManualHistory.some(
              (entry) => entry.summary.diagnosisId === item.diagnosisId,
            ),
        ),
      ].sort(
        (left, right) =>
          new Date(right.detectedAt).getTime() -
          new Date(left.detectedAt).getTime(),
      );
      setDiagnosisHistory(mergedHistory);

      if (mergedHistory.length === 0) {
        setSelectedHistoryDiagnosisId(null);
        setSelectedHistoryDiagnosis(null);
        return;
      }

      const nextSelectedSummary =
        mergedHistory.find(
          (item) =>
            item.diagnosisId === selectedHistoryDiagnosisId &&
            (item.reviewed || item.status !== 'WATCH'),
        ) ??
        mergedHistory.find(
          (item) => item.reviewed || item.status !== 'WATCH',
        ) ??
        null;

      if (!nextSelectedSummary) {
        setSelectedHistoryDiagnosisId(null);
        setSelectedHistoryDiagnosis(null);
        return;
      }

      if (nextSelectedSummary.triggerType === 'MANUAL') {
        const localEntry = localManualHistory.find(
          (entry) =>
            entry.summary.diagnosisId === nextSelectedSummary.diagnosisId,
        );
        if (localEntry) {
          setSelectedHistoryDiagnosisId(nextSelectedSummary.diagnosisId);
          setSelectedHistoryDiagnosis(null);
          completeManualDiagnosis(localEntry.detail);
          return;
        }
      }

      clearManualDiagnosis();
      const detail = await fetchDiagnosisDetail(
        nextSelectedSummary.diagnosisId,
      );
      setSelectedHistoryDiagnosisId(nextSelectedSummary.diagnosisId);
      setSelectedHistoryDiagnosis(detail);
      await reviewDiagnosisIfNeeded(detail.diagnosisId, detail.reviewed);
    } catch {
      setNotice('진단 이력을 불러오지 못했습니다.');
      setSelectedHistoryDiagnosis(null);
    } finally {
      setHistoryLoading(false);
      setLoadingMessage(null);
    }
  };

  const openHistoryDiagnosisDetail = async (item: DiagnosisRecordSummary) => {
    if (item.triggerType === 'MANUAL') {
      const localEntry = localManualHistory.find(
        (entry) => entry.summary.diagnosisId === item.diagnosisId,
      );
      if (localEntry) {
        setSelectedHistoryDiagnosisId(item.diagnosisId);
        setSelectedHistoryDiagnosis(null);
        completeManualDiagnosis(localEntry.detail);
        return;
      }
    }

    if (item.status === 'WATCH' && !item.reviewed && telemetry.gear !== 'P') {
      setNotice('주행을 멈추고 P 상태에서 다시 확인해 주세요.');
      return;
    }

    try {
      if (item.status === 'WATCH' && !item.reviewed) {
        setLoadingMessage('상세 점검 질문을 생성하는 중입니다.');
        await prepareDetailedDiagnosisSession(item.diagnosisId);
        return;
      }

      clearManualDiagnosis();
      const detail = await fetchDiagnosisDetail(item.diagnosisId);
      setSelectedHistoryDiagnosisId(item.diagnosisId);
      setSelectedHistoryDiagnosis(detail);
      await reviewDiagnosisIfNeeded(detail.diagnosisId, detail.reviewed);
    } catch {
      setNotice('진단 상세 정보를 불러오지 못했습니다.');
    } finally {
      setLoadingMessage(null);
    }
  };

  const handleProceedToSelfCheck = async () => {
    const watchDiagnosis =
      pendingWatchDiagnosis ??
      (activeDiagnosis?.status === 'WATCH' ? activeDiagnosis : null);

    if (!watchDiagnosis) {
      return;
    }
    if (telemetry.gear !== 'P') {
      setNotice('상세 진단은 P 상태에서만 시작할 수 있습니다.');
      return;
    }

    setLoadingMessage('상세 점검 질문을 생성하는 중입니다.');
    try {
      clearManualDiagnosis();
      await retryAsync(
        () => prepareDetailedDiagnosisSession(watchDiagnosis.diagnosisId),
        3,
        500,
      );
    } catch {
      setNotice('상세 점검 질문을 불러오지 못했습니다.');
    } finally {
      setLoadingMessage(null);
    }
  };

  const handleShowResult = async () => {
    showResult();

    if (!activeDiagnosis || activeDiagnosis.triggerType === 'MANUAL') {
      return;
    }

    try {
      await reviewDiagnosisIfNeeded(
        activeDiagnosis.diagnosisId,
        activeDiagnosis.reviewed,
      );
    } catch {
      setNotice('진단 확인 상태를 갱신하지 못했습니다.');
    }
  };

  useEffect(() => {
    let active = true;

    refreshPendingCount().catch(() => {
      if (active) {
        setNotice('미점검 진단 건수를 불러오지 못했습니다.');
      }
    });

    const cleanup = initializeWebsocketClient({
      onTelemetry: updateTelemetry,
      onDiagnosis: async (diagnosis) => {
        syncDiagnosisRecord(diagnosis);
        receiveDiagnosis(diagnosis);

        try {
          if (active) {
            await refreshPendingCount();
          }
        } catch {
          if (active) {
            setNotice('진단 상태를 동기화하지 못했습니다.');
          }
        }
      },
      onConnectionStatusChange: (status) => {
        if (!active) {
          return;
        }

        setConnectionStatus(status);
        if (status === 'connected') {
          setConnectionError(null);
        }
      },
      onError: (message) => {
        if (!active) {
          return;
        }

        setConnectionError(message);
      },
    });

    return () => {
      active = false;
      cleanup();
    };
  }, [receiveDiagnosis, updateTelemetry]);

  useEffect(() => {
    if (!notice) {
      return undefined;
    }

    const timer = window.setTimeout(() => setNotice(null), 2200);
    return () => window.clearTimeout(timer);
  }, [notice]);

  const content = useMemo(() => {
    const watchAlertDiagnosis =
      pendingWatchDiagnosis ??
      (activeDiagnosis?.status === 'WATCH' ? activeDiagnosis : null);

    if (
      !activeDiagnosis &&
      !manualDiagnosisResult &&
      !watchAlertDiagnosis &&
      screen !== 'MAIN_DASHBOARD' &&
      screen !== 'DIAGNOSIS_HISTORY'
    ) {
      return null;
    }

    switch (screen) {
      case 'DIAGNOSIS_HISTORY':
        return (
          <DiagnosisHistoryScreen
            history={diagnosisHistory}
            selectedDiagnosisId={selectedHistoryDiagnosisId}
            selectedDiagnosis={selectedHistoryDiagnosis}
            selectedManualDiagnosis={
              selectedHistoryDiagnosisId
                ? localManualHistory.find(
                    (entry) =>
                      entry.summary.diagnosisId === selectedHistoryDiagnosisId,
                  )?.detail ?? null
                : null
            }
            loading={historyLoading}
            onBack={closeHistory}
            onSelectDiagnosis={(item) => {
              void openHistoryDiagnosisDetail(item);
            }}
          />
        );
      case 'WATCH_ALERT':
        return watchAlertDiagnosis ? (
          <WatchAlertScreen
            telemetry={telemetry}
            status={vehicleStatus}
            diagnosis={watchAlertDiagnosis}
            onDismiss={dismissWatch}
            onProceed={() => {
              void handleProceedToSelfCheck();
            }}
          />
        ) : null;
      case 'AI_SELF_CHECK':
        return activeDiagnosis ? (
          <SelfCheckScreen
            diagnosis={activeDiagnosis}
            currentQuestionIndex={currentQuestionIndex}
            onAnswer={(questionId, answer) => {
              setLoadingMessage('답변을 분석하는 중입니다.');
              void handleDetailedDiagnosisAnswer(questionId, answer)
                .catch(() => {
                  setNotice('질문 답변을 반영하지 못했습니다.');
                })
                .finally(() => {
                  setLoadingMessage(null);
                });
            }}
          />
        ) : null;
      case 'CHECK_COMPLETE':
        return activeDiagnosis ? (
          <CheckCompleteScreen
            diagnosis={activeDiagnosis}
            onShowResult={() => {
              void handleShowResult();
            }}
          />
        ) : null;
      case 'RESULT_GUIDE':
        if (manualDiagnosisResult) {
          return (
            <ManualResultGuideScreen
              result={manualDiagnosisResult}
              primaryActionLabel="대시보드로"
              onPrimaryAction={resetToMain}
            />
          );
        }
        return activeDiagnosis ? (
          <ResultGuideScreen
            diagnosis={activeDiagnosis}
            primaryActionLabel="대시보드로"
            onPrimaryAction={resetToMain}
          />
        ) : null;
      case 'MAIN_DASHBOARD':
      default: {
        const latestPendingDiagnosis =
          diagnosisHistory.find((item) => !item.reviewed) ??
          (activeDiagnosis && !activeDiagnosis.reviewed
            ? {
                diagnosisId: activeDiagnosis.diagnosisId,
                detectedAt: activeDiagnosis.detectedAt,
                reviewed: activeDiagnosis.reviewed,
                status: activeDiagnosis.status,
                triggerType: activeDiagnosis.triggerType,
                jobId: activeDiagnosis.jobId,
                title: activeDiagnosis.title,
                anomalyProbability: activeDiagnosis.anomalyProbability,
                message: activeDiagnosis.message,
                evidence: activeDiagnosis.evidence,
                causes: activeDiagnosis.causes,
                checklist: activeDiagnosis.checklist,
                solution: activeDiagnosis.solution,
              }
            : null);

        return (
          <MainDashboardScreen
            telemetry={telemetry}
            vehicleStatus={vehicleStatus}
            diagnosis={latestPendingDiagnosis}
            pendingCount={pendingCount}
            manualDiagnosis={manualDiagnosis}
            onRequestDiagnosis={openManualDiagnosisInput}
            onOpenHistory={() => {
              void openDiagnosisHistory();
            }}
          />
        );
      }
    }
  }, [
    activeDiagnosis,
    closeHistory,
    currentQuestionIndex,
    diagnosisHistory,
    dismissWatch,
    historyLoading,
    localManualHistory,
    manualDiagnosis,
    manualDiagnosisResult,
    openManualDiagnosisInput,
    pendingCount,
    pendingWatchDiagnosis,
    resetToMain,
    screen,
    selectedHistoryDiagnosis,
    selectedHistoryDiagnosisId,
    telemetry,
    vehicleStatus,
    manualDiagnosisResult,
  ]);

  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-[#050608] px-8 py-10 text-white">
      <div className="pointer-events-none absolute inset-0 -z-10 bg-[radial-gradient(circle_at_top,rgba(215,168,94,0.16),transparent_26%),radial-gradient(circle_at_80%_20%,rgba(134,214,195,0.08),transparent_24%),linear-gradient(180deg,#030406,#08090c)]" />
      <IviFrame>
        <HeaderBar status={vehicleStatus} connectionStatus={connectionStatus} />
        <div className="relative flex-1 overflow-hidden">
          <AnimatePresence mode="wait">
            <motion.div key={screen} {...screenMotion} className="h-full">
              {content}
            </motion.div>
          </AnimatePresence>
          <AnimatePresence>
            {notice ? (
              <motion.div
                initial={{ opacity: 0, y: 16 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, y: 16 }}
                className="absolute bottom-4 right-4 rounded-2xl border border-white/10 bg-black/40 px-4 py-3 text-sm text-zinc-200 backdrop-blur-xl"
              >
                {notice}
              </motion.div>
            ) : null}
          </AnimatePresence>
          {connectionError ? (
            <ConnectionErrorPanel
              title="실시간 연결 오류"
              message={connectionError}
              onRetry={() => window.location.reload()}
            />
          ) : null}
          {loadingMessage ? <LoadingOverlay message={loadingMessage} /> : null}
          <ManualDiagnosisModal
              open={
                manualDiagnosis.status === 'input_open' ||
                manualDiagnosis.status === 'submitting' ||
                manualDiagnosis.status === 'failed'
              }
              draftText={manualDiagnosis.draftText}
              isListening={manualDiagnosis.isListening}
              speechSupported={speechSupported}
              submitting={manualDiagnosis.status === 'submitting'}
              errorMessage={manualDiagnosis.errorMessage}
              onClose={() => {
                recognitionRef.current?.stop();
                closeManualDiagnosisInput();
            }}
            onTextChange={setManualDiagnosisDraftText}
            onToggleListening={() => {
              void (async () => {
                if (!speechSupported || !recognitionRef.current) {
                  setNotice(
                    '현재 브라우저에서는 음성 인식을 지원하지 않습니다.',
                  );
                  return;
                }

                if (manualDiagnosis.isListening) {
                  clearSilenceTimer();
                  recognitionRef.current.stop();
                  setManualDiagnosisListening(false);
                  return;
                }

                try {
                  await requestMicrophoneAccess();
                  setManualDiagnosisTranscript('');
                  recognitionRef.current.start();
                  setManualDiagnosisListening(true);
                  scheduleSilenceStop();
                } catch {
                  clearSilenceTimer();
                  setManualDiagnosisListening(false);
                  setNotice(
                    '마이크 권한이 없거나 현재 브라우저에서 음성 입력을 지원하지 않습니다.',
                  );
                }
              })();
            }}
            onSubmit={() => {
              void handleSubmitManualDiagnosis();
            }}
          />
        </div>
      </IviFrame>
    </main>
  );
}

export default App;
