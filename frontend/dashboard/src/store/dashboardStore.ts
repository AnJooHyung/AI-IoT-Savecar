import { create } from 'zustand';
import type {
  ChecklistAnswer,
  DiagnosisRecordDetail,
  DiagnosisRecordSummary,
  ManualDiagnosisViewModel,
} from '../types/diagnosis';
import type {
  DashboardScreen,
  LightTelemetry,
  VehicleStatus,
} from '../types/telemetry';

type ManualDiagnosisState = {
  status: 'idle' | 'input_open' | 'submitting' | 'failed' | 'completed';
  mode: 'text' | 'voice';
  draftText: string;
  isListening: boolean;
  transcript: string;
  errorMessage: string | null;
};

type IssueSuppressionSource = 'dismissed' | 'self_check_same_issue';

type IssueSuppression = {
  issueKey: string;
  source: IssueSuppressionSource;
  expiresAt: number | null;
};

type DashboardStore = {
  vehicleStatus: VehicleStatus;
  screen: DashboardScreen;
  telemetry: LightTelemetry;
  activeDiagnosis: DiagnosisRecordDetail | null;
  pendingWatchDiagnosis: DiagnosisRecordDetail | null;
  diagnosisHistory: DiagnosisRecordSummary[];
  selectedHistoryDiagnosisId: string | null;
  selectedHistoryDiagnosis: DiagnosisRecordDetail | null;
  detailSessionId: string | null;
  pendingCount: number;
  currentQuestionIndex: number;
  checklistAnswers: Record<string, ChecklistAnswer>;
  historyLoading: boolean;
  manualDiagnosis: ManualDiagnosisState;
  manualDiagnosisResult: ManualDiagnosisViewModel | null;
  issueSuppressions: IssueSuppression[];
  updateTelemetry: (telemetry: Partial<LightTelemetry>) => void;
  receiveDiagnosis: (diagnosis: DiagnosisRecordDetail) => void;
  setDiagnosisHistory: (history: DiagnosisRecordSummary[]) => void;
  setActiveDiagnosis: (diagnosis: DiagnosisRecordDetail | null) => void;
  setSelectedHistoryDiagnosis: (
    diagnosis: DiagnosisRecordDetail | null,
  ) => void;
  setSelectedHistoryDiagnosisId: (diagnosisId: string | null) => void;
  setDetailSessionId: (sessionId: string | null) => void;
  setPendingCount: (count: number) => void;
  setCurrentQuestionIndex: (index: number) => void;
  setHistoryLoading: (loading: boolean) => void;
  openManualDiagnosisInput: () => void;
  closeManualDiagnosisInput: () => void;
  setManualDiagnosisMode: (mode: 'text' | 'voice') => void;
  setManualDiagnosisDraftText: (text: string) => void;
  setManualDiagnosisTranscript: (text: string) => void;
  setManualDiagnosisListening: (listening: boolean) => void;
  startManualDiagnosisSubmit: () => void;
  failManualDiagnosis: (message: string) => void;
  completeManualDiagnosis: (result: ManualDiagnosisViewModel) => void;
  clearManualDiagnosis: () => void;
  openHistory: () => void;
  closeHistory: () => void;
  startSelfCheck: () => void;
  answerQuestion: (questionId: string, answer: ChecklistAnswer) => void;
  showResult: () => void;
  dismissWatch: () => void;
  resetToMain: () => void;
  markDiagnosisReviewedLocally: (diagnosisId: string) => void;
};

const initialTelemetry: LightTelemetry = {
  speed: 0,
  rpm: 820,
  gear: 'P',
};

const initialManualDiagnosis: ManualDiagnosisState = {
  status: 'idle',
  mode: 'text',
  draftText: '',
  isListening: false,
  transcript: '',
  errorMessage: null,
};

const AUTO_WATCH_HISTORY_COOLDOWN_MS = 5 * 60 * 1000;
const DUPLICATE_HISTORY_WINDOW_MS = 30 * 1000;
const DISMISSED_ISSUE_SNOOZE_MS = 10 * 60 * 1000;

const canonicalDiagnosisTitle = (title: string) => {
  const normalized = title.trim();
  const upper = normalized.toUpperCase();

  if (
    (upper.includes('EXHAUST') && upper.includes('OVERHEAT')) ||
    normalized.includes('배기/촉매 과열')
  ) {
    return 'EXHAUST_OVERHEAT';
  }

  if (upper.includes('COOLING') || normalized.includes('냉각')) {
    return 'COOLING_DEGRADATION';
  }

  if (upper.includes('NORMAL') || normalized.includes('정상')) {
    return 'NORMAL';
  }

  return upper.replace(/[\s_-]+/g, '');
};

const resolveDiagnosisScore = (
  diagnosis: Pick<DiagnosisRecordSummary, 'anomalyProbability' | 'causes'>,
) => diagnosis.causes[0]?.score ?? diagnosis.anomalyProbability;

const isRecentSemanticDuplicate = (
  history: DiagnosisRecordSummary[],
  diagnosis: DiagnosisRecordDetail,
) => {
  const latest = history[0];
  if (!latest) {
    return false;
  }

  const timeDiff =
    new Date(diagnosis.detectedAt).getTime() -
    new Date(latest.detectedAt).getTime();
  if (Math.abs(timeDiff) > DUPLICATE_HISTORY_WINDOW_MS) {
    return false;
  }

  return (
    latest.status === diagnosis.status &&
    canonicalDiagnosisTitle(latest.title) ===
      canonicalDiagnosisTitle(diagnosis.title) &&
    Math.abs(
      resolveDiagnosisScore(latest) - resolveDiagnosisScore(diagnosis),
    ) <= 1
  );
};

const shouldPersistDiagnosisInHistory = (
  history: DiagnosisRecordSummary[],
  diagnosis: DiagnosisRecordDetail,
) => {
  if (isRecentSemanticDuplicate(history, diagnosis)) {
    return false;
  }

  if (diagnosis.triggerType !== 'AUTO') {
    return true;
  }

  if (diagnosis.status === 'NORMAL') {
    return false;
  }

  const autoHistory = history.filter((item) => item.triggerType === 'AUTO');
  const latestAuto = autoHistory[0];

  if (!latestAuto) {
    return diagnosis.status === 'WATCH';
  }

  if (
    canonicalDiagnosisTitle(latestAuto.title) !==
    canonicalDiagnosisTitle(diagnosis.title)
  ) {
    return true;
  }

  if (latestAuto.status !== diagnosis.status) {
    return true;
  }

  const latestAutoWatch = autoHistory.find((item) => item.status === 'WATCH');
  if (!latestAutoWatch) {
    return true;
  }

  return (
    new Date(diagnosis.detectedAt).getTime() -
      new Date(latestAutoWatch.detectedAt).getTime() >=
    AUTO_WATCH_HISTORY_COOLDOWN_MS
  );
};

const shouldOpenWatchAlert = (
  state: DashboardStore,
  diagnosis: DiagnosisRecordDetail,
  shouldPersistInHistory: boolean,
) => {
  if (diagnosis.status !== 'WATCH') {
    return false;
  }
  if (diagnosis.triggerType === 'MANUAL') {
    return true;
  }
  if (!shouldPersistInHistory) {
    return false;
  }
  if (!state.activeDiagnosis) {
    return true;
  }

  return !(
    state.activeDiagnosis.status === 'WATCH' &&
    !state.activeDiagnosis.reviewed &&
    canonicalDiagnosisTitle(state.activeDiagnosis.title) ===
      canonicalDiagnosisTitle(diagnosis.title)
  );
};

const shouldLockActiveDiagnosis = (screen: DashboardScreen) =>
  screen === 'WATCH_ALERT' ||
  screen === 'AI_SELF_CHECK' ||
  screen === 'CHECK_COMPLETE' ||
  screen === 'RESULT_GUIDE' ||
  screen === 'DIAGNOSIS_HISTORY';

const isSelfCheckProtectedScreen = (screen: DashboardScreen) =>
  screen === 'WATCH_ALERT' ||
  screen === 'AI_SELF_CHECK' ||
  screen === 'CHECK_COMPLETE' ||
  screen === 'RESULT_GUIDE';

const pruneIssueSuppressions = (
  suppressions: IssueSuppression[],
  now: number,
) =>
  suppressions.filter(
    (suppression) =>
      suppression.source === 'self_check_same_issue' ||
      suppression.expiresAt === null ||
      suppression.expiresAt > now,
  );

const replaceIssueSuppression = (
  suppressions: IssueSuppression[],
  nextSuppression: IssueSuppression,
) => [
  ...suppressions.filter(
    (suppression) =>
      !(
        suppression.issueKey === nextSuppression.issueKey &&
        suppression.source === nextSuppression.source
      ),
  ),
  nextSuppression,
];

const clearSelfCheckIssueSuppressions = (suppressions: IssueSuppression[]) =>
  suppressions.filter(
    (suppression) => suppression.source !== 'self_check_same_issue',
  );

const sortByDetectedAtDesc = (history: DiagnosisRecordSummary[]) =>
  [...history].sort(
    (left, right) =>
      new Date(right.detectedAt).getTime() -
      new Date(left.detectedAt).getTime(),
  );

export const useDashboardStore = create<DashboardStore>((set) => ({
  vehicleStatus: 'NORMAL',
  screen: 'MAIN_DASHBOARD',
  telemetry: initialTelemetry,
  activeDiagnosis: null,
  pendingWatchDiagnosis: null,
  diagnosisHistory: [],
  selectedHistoryDiagnosisId: null,
  selectedHistoryDiagnosis: null,
  detailSessionId: null,
  pendingCount: 0,
  currentQuestionIndex: 0,
  checklistAnswers: {},
  historyLoading: false,
  manualDiagnosis: initialManualDiagnosis,
  manualDiagnosisResult: null,
  issueSuppressions: [],
  updateTelemetry: (telemetry) =>
    set((state) => ({
      telemetry: {
        ...state.telemetry,
        ...telemetry,
      },
    })),
  receiveDiagnosis: (diagnosis) =>
    set((state) => {
      const now = Date.now();
      const issueSuppressions = pruneIssueSuppressions(
        state.issueSuppressions,
        now,
      );
      const incomingIssueKey = canonicalDiagnosisTitle(diagnosis.title);
      const activeIssueKey = state.activeDiagnosis
        ? canonicalDiagnosisTitle(state.activeDiagnosis.title)
        : null;
      const sameIssueWhileProtected =
        diagnosis.triggerType === 'AUTO' &&
        isSelfCheckProtectedScreen(state.screen) &&
        activeIssueKey === incomingIssueKey;
      const dismissedSuppressionActive =
        diagnosis.triggerType === 'AUTO' &&
        issueSuppressions.some(
          (suppression) =>
            suppression.source === 'dismissed' &&
            suppression.issueKey === incomingIssueKey,
        );
      const suppressedByPolicy =
        diagnosis.status === 'WATCH' &&
        (sameIssueWhileProtected || dismissedSuppressionActive);

      const historyItem: DiagnosisRecordSummary = {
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
      };

      const shouldPersistInHistory = suppressedByPolicy
        ? false
        : shouldPersistDiagnosisInHistory(state.diagnosisHistory, diagnosis);
      const nextHistory = shouldPersistInHistory
        ? sortByDetectedAtDesc([
            historyItem,
            ...state.diagnosisHistory.filter(
              (item) => item.diagnosisId !== diagnosis.diagnosisId,
            ),
          ])
        : state.diagnosisHistory;

      const nextPendingCount = nextHistory.filter(
        (item) => item.status === 'WATCH' && !item.reviewed,
      ).length;
      const preserveCurrentDiagnosis =
        shouldLockActiveDiagnosis(state.screen) && state.activeDiagnosis;
      const nextActiveDiagnosis = preserveCurrentDiagnosis
        ? state.activeDiagnosis
        : diagnosis;
      const blockPendingWatchReplacement =
        isSelfCheckProtectedScreen(state.screen) && preserveCurrentDiagnosis;
      const nextPendingWatchDiagnosis =
        diagnosis.status === 'WATCH'
          ? suppressedByPolicy || blockPendingWatchReplacement
            ? state.pendingWatchDiagnosis
            : diagnosis
          : null;

      if (diagnosis.status !== 'WATCH') {
        return {
          activeDiagnosis: nextActiveDiagnosis,
          pendingWatchDiagnosis: nextPendingWatchDiagnosis,
          diagnosisHistory: nextHistory,
          pendingCount: nextPendingCount,
          issueSuppressions: [],
          vehicleStatus: 'NORMAL' as const,
        };
      }

      const nextIssueSuppressions = sameIssueWhileProtected
        ? replaceIssueSuppression(issueSuppressions, {
            issueKey: incomingIssueKey,
            source: 'self_check_same_issue',
            expiresAt: null,
          })
        : issueSuppressions;

      return {
        activeDiagnosis: nextActiveDiagnosis,
        pendingWatchDiagnosis: nextPendingWatchDiagnosis,
        diagnosisHistory: nextHistory,
        vehicleStatus: diagnosis.status,
        issueSuppressions: nextIssueSuppressions,
        screen: preserveCurrentDiagnosis
          ? state.screen
          : shouldOpenWatchAlert(state, diagnosis, shouldPersistInHistory)
            ? ('WATCH_ALERT' as const)
            : state.screen,
        currentQuestionIndex: preserveCurrentDiagnosis
          ? state.currentQuestionIndex
          : 0,
        checklistAnswers: preserveCurrentDiagnosis
          ? state.checklistAnswers
          : {},
        pendingCount: nextPendingCount,
      };
    }),
  setDiagnosisHistory: (history) => set({ diagnosisHistory: history }),
  setActiveDiagnosis: (diagnosis) => set({ activeDiagnosis: diagnosis }),
  setSelectedHistoryDiagnosis: (diagnosis) =>
    set({ selectedHistoryDiagnosis: diagnosis }),
  setSelectedHistoryDiagnosisId: (diagnosisId) =>
    set({ selectedHistoryDiagnosisId: diagnosisId }),
  setDetailSessionId: (sessionId) => set({ detailSessionId: sessionId }),
  setPendingCount: (count) => set({ pendingCount: count }),
  setCurrentQuestionIndex: (index) => set({ currentQuestionIndex: index }),
  setHistoryLoading: (loading) => set({ historyLoading: loading }),
  openManualDiagnosisInput: () =>
    set({
      manualDiagnosis: {
        ...initialManualDiagnosis,
        status: 'input_open',
      },
      manualDiagnosisResult: null,
    }),
  closeManualDiagnosisInput: () =>
    set({
      manualDiagnosis: initialManualDiagnosis,
    }),
  setManualDiagnosisMode: (mode) =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        mode,
      },
    })),
  setManualDiagnosisDraftText: (text) =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        status:
          state.manualDiagnosis.status === 'failed'
            ? 'input_open'
            : state.manualDiagnosis.status,
        draftText: text,
        errorMessage: null,
      },
    })),
  setManualDiagnosisTranscript: (text) =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        transcript: text,
        draftText:
          state.manualDiagnosis.mode === 'voice'
            ? text
            : state.manualDiagnosis.draftText,
        status:
          state.manualDiagnosis.status === 'failed'
            ? 'input_open'
            : state.manualDiagnosis.status,
        errorMessage: null,
      },
    })),
  setManualDiagnosisListening: (listening) =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        isListening: listening,
        errorMessage: listening ? null : state.manualDiagnosis.errorMessage,
      },
    })),
  startManualDiagnosisSubmit: () =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        status: 'submitting',
        isListening: false,
        errorMessage: null,
      },
    })),
  failManualDiagnosis: (message) =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        status: 'failed',
        isListening: false,
        errorMessage: message,
      },
    })),
  completeManualDiagnosis: (result) =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        status: 'completed',
        isListening: false,
        errorMessage: null,
      },
      manualDiagnosisResult: result,
    })),
  clearManualDiagnosis: () =>
    set({
      manualDiagnosis: initialManualDiagnosis,
      manualDiagnosisResult: null,
    }),
  openHistory: () => set({ screen: 'DIAGNOSIS_HISTORY' }),
  closeHistory: () => set({ screen: 'MAIN_DASHBOARD', detailSessionId: null }),
  startSelfCheck: () =>
    set((state) => {
      if (!state.activeDiagnosis) {
        return state;
      }

      const issueSuppressions = replaceIssueSuppression(
        pruneIssueSuppressions(state.issueSuppressions, Date.now()),
        {
          issueKey: canonicalDiagnosisTitle(state.activeDiagnosis.title),
          source: 'self_check_same_issue',
          expiresAt: null,
        },
      );

      return {
        screen: 'AI_SELF_CHECK' as const,
        currentQuestionIndex: 0,
        checklistAnswers: {},
        issueSuppressions,
        pendingWatchDiagnosis: null,
        detailSessionId: state.detailSessionId,
      };
    }),
  answerQuestion: (questionId, answer) =>
    set((state) => {
      if (!state.activeDiagnosis) {
        return state;
      }

      const nextAnswers = {
        ...state.checklistAnswers,
        [questionId]: answer,
      };
      const nextIndex = state.currentQuestionIndex + 1;
      const allAnswered = nextIndex >= state.activeDiagnosis.checklist.length;

      return {
        checklistAnswers: nextAnswers,
        currentQuestionIndex: allAnswered
          ? state.currentQuestionIndex
          : nextIndex,
        screen: allAnswered ? 'CHECK_COMPLETE' : 'AI_SELF_CHECK',
      };
    }),
  showResult: () => set({ screen: 'RESULT_GUIDE' }),
  dismissWatch: () =>
    set((state) => {
      const now = Date.now();
      const warningDiagnosis =
        state.pendingWatchDiagnosis ??
        (state.activeDiagnosis?.status === 'WATCH'
          ? state.activeDiagnosis
          : null);
      const issueSuppressions = clearSelfCheckIssueSuppressions(
        pruneIssueSuppressions(state.issueSuppressions, now),
      );
      const nextIssueSuppressions =
        warningDiagnosis && warningDiagnosis.triggerType === 'AUTO'
          ? replaceIssueSuppression(issueSuppressions, {
              issueKey: canonicalDiagnosisTitle(warningDiagnosis.title),
              source: 'dismissed',
              expiresAt: now + DISMISSED_ISSUE_SNOOZE_MS,
            })
          : issueSuppressions;

      return {
        screen: 'MAIN_DASHBOARD' as const,
        vehicleStatus: state.vehicleStatus,
        issueSuppressions: nextIssueSuppressions,
        pendingWatchDiagnosis: null,
        detailSessionId: null,
      };
    }),
  resetToMain: () =>
    set((state) => ({
      vehicleStatus: state.diagnosisHistory[0]?.status ?? state.vehicleStatus,
      screen: 'MAIN_DASHBOARD',
      currentQuestionIndex: 0,
      checklistAnswers: {},
      manualDiagnosisResult: null,
      issueSuppressions: clearSelfCheckIssueSuppressions(
        pruneIssueSuppressions(state.issueSuppressions, Date.now()),
      ),
      pendingWatchDiagnosis: null,
      detailSessionId: null,
    })),
  markDiagnosisReviewedLocally: (diagnosisId) =>
    set((state) => {
      const activeDiagnosis =
        state.activeDiagnosis?.diagnosisId === diagnosisId
          ? { ...state.activeDiagnosis, reviewed: true }
          : state.activeDiagnosis;
      const pendingWatchDiagnosis =
        state.pendingWatchDiagnosis?.diagnosisId === diagnosisId
          ? null
          : state.pendingWatchDiagnosis;
      const selectedHistoryDiagnosis =
        state.selectedHistoryDiagnosis?.diagnosisId === diagnosisId
          ? { ...state.selectedHistoryDiagnosis, reviewed: true }
          : state.selectedHistoryDiagnosis;
      const nextHistory = state.diagnosisHistory.map((item) =>
        item.diagnosisId === diagnosisId ? { ...item, reviewed: true } : item,
      );
      const pendingCount = nextHistory.filter(
        (item) => item.status === 'WATCH' && !item.reviewed,
      ).length;

      return {
        activeDiagnosis,
        pendingWatchDiagnosis,
        selectedHistoryDiagnosis,
        diagnosisHistory: nextHistory,
        pendingCount,
        vehicleStatus: pendingCount > 0 ? 'WATCH' : 'NORMAL',
      };
    }),
}));
