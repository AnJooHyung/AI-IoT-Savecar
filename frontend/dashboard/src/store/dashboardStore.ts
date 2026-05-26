import { create } from 'zustand';
import type {
  CauseCandidate,
  ChecklistAnswer,
  DiagnosisRecordDetail,
  DiagnosisRecordSummary,
} from '../types/diagnosis';
import type {
  DashboardScreen,
  LightTelemetry,
  VehicleStatus,
} from '../types/telemetry';

type ManualDiagnosisState = {
  status: 'idle' | 'starting' | 'collecting' | 'completed';
  jobId: string | null;
  startedAt: string | null;
  suppressAutoResults: boolean;
};

type DashboardStore = {
  vehicleStatus: VehicleStatus;
  screen: DashboardScreen;
  telemetry: LightTelemetry;
  activeDiagnosis: DiagnosisRecordDetail | null;
  diagnosisHistory: DiagnosisRecordSummary[];
  selectedHistoryDiagnosisId: string | null;
  selectedHistoryDiagnosis: DiagnosisRecordDetail | null;
  pendingCount: number;
  currentQuestionIndex: number;
  checklistAnswers: Record<string, ChecklistAnswer>;
  historyLoading: boolean;
  manualDiagnosis: ManualDiagnosisState;
  updateTelemetry: (telemetry: Partial<LightTelemetry>) => void;
  receiveDiagnosis: (diagnosis: DiagnosisRecordDetail) => void;
  setDiagnosisHistory: (history: DiagnosisRecordSummary[]) => void;
  setActiveDiagnosis: (diagnosis: DiagnosisRecordDetail | null) => void;
  setSelectedHistoryDiagnosis: (diagnosis: DiagnosisRecordDetail | null) => void;
  setSelectedHistoryDiagnosisId: (diagnosisId: string | null) => void;
  setPendingCount: (count: number) => void;
  setHistoryLoading: (loading: boolean) => void;
  startManualDiagnosisRequest: () => void;
  markManualDiagnosisCollecting: (jobId: string) => void;
  completeManualDiagnosis: () => void;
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
  jobId: null,
  startedAt: null,
  suppressAutoResults: false,
};

const AUTO_WATCH_HISTORY_COOLDOWN_MS = 5 * 60 * 1000;
const DUPLICATE_HISTORY_WINDOW_MS = 30 * 1000;

const normalizeProbabilities = (candidates: CauseCandidate[]) => {
  const total = candidates.reduce((sum, item) => sum + item.probability, 0);
  if (total === 0) {
    return candidates;
  }

  const normalized = candidates.map((candidate, index) => {
    if (index === candidates.length - 1) {
      const used = candidates
        .slice(0, -1)
        .reduce(
          (sum, item) => sum + Math.round((item.probability / total) * 100),
          0,
        );
      return { ...candidate, probability: Math.max(0, 100 - used) };
    }

    return {
      ...candidate,
      probability: Math.round((candidate.probability / total) * 100),
    };
  });

  return normalized.sort((a, b) => b.probability - a.probability);
};

const rebalanceCauses = (
  causes: CauseCandidate[],
  answer: ChecklistAnswer,
  index: number,
): CauseCandidate[] => {
  const shifts: Record<ChecklistAnswer, number[]> = {
    YES: [5, 0, -5],
    NO: [-3, 4, -1],
    UNKNOWN: [1, -1, 0],
  };

  return normalizeProbabilities(
    causes.map((cause, causeIndex) => {
      const shiftVector = shifts[answer];
      const rawShift = shiftVector[causeIndex] ?? 0;
      const damping = Math.max(1, 3 - Math.floor(index / 2));
      return {
        ...cause,
        probability: Math.max(1, cause.probability + rawShift * damping),
      };
    }),
  );
};

const canonicalDiagnosisTitle = (title: string) => {
  const normalized = title.trim();
  const upper = normalized.toUpperCase();

  if (
    (upper.includes('DPF') && upper.includes('BLOCKAGE')) ||
    normalized.includes('DPF 막힘')
  ) {
    return 'DPF_BLOCKAGE';
  }
  if (
    (upper.includes('EXHAUST') && upper.includes('OVERHEAT')) ||
    normalized.includes('배기/촉매 과열')
  ) {
    return 'EXHAUST_OVERHEAT';
  }
  if (upper.includes('COOLING') || normalized.includes('냉각')) {
    return 'COOLING_DEGRADATION';
  }
  if (
    (upper.includes('SMELL') && upper.includes('EXHAUST')) ||
    normalized.includes('매연') ||
    normalized.includes('배기가스')
  ) {
    return 'SMELL_EXHAUST';
  }
  if (
    (upper.includes('SMELL') && upper.includes('BURN')) ||
    normalized.includes('타는 냄새')
  ) {
    return 'SMELL_BURNING';
  }
  if (
    (upper.includes('SMELL') && upper.includes('FUEL')) ||
    normalized.includes('연료 냄새')
  ) {
    return 'SMELL_FUEL';
  }
  if (upper.includes('NORMAL') || normalized.includes('정상')) {
    return 'NORMAL';
  }

  return upper.replace(/[\s_-]+/g, '');
};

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
    Math.abs(latest.anomalyProbability - diagnosis.anomalyProbability) <= 1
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

  if (diagnosis.status === 'NORMAL') {
    return false;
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
  screen === 'AI_SELF_CHECK' ||
  screen === 'CHECK_COMPLETE' ||
  screen === 'RESULT_GUIDE' ||
  screen === 'DIAGNOSIS_HISTORY';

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
  diagnosisHistory: [],
  selectedHistoryDiagnosisId: null,
  selectedHistoryDiagnosis: null,
  pendingCount: 0,
  currentQuestionIndex: 0,
  checklistAnswers: {},
  historyLoading: false,
  manualDiagnosis: initialManualDiagnosis,
  updateTelemetry: (telemetry) =>
    set((state) => ({
      telemetry: {
        ...state.telemetry,
        ...telemetry,
      },
    })),
  receiveDiagnosis: (diagnosis) =>
    set((state) => {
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

      const shouldPersistInHistory = shouldPersistDiagnosisInHistory(
        state.diagnosisHistory,
        diagnosis,
      );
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

      if (diagnosis.status !== 'WATCH') {
        return {
          activeDiagnosis: nextActiveDiagnosis,
          diagnosisHistory: nextHistory,
          pendingCount: nextPendingCount,
          vehicleStatus: 'NORMAL' as const,
        };
      }

      return {
        activeDiagnosis: nextActiveDiagnosis,
        diagnosisHistory: nextHistory,
        vehicleStatus: diagnosis.status,
        screen:
          preserveCurrentDiagnosis
            ? state.screen
            : shouldOpenWatchAlert(state, diagnosis, shouldPersistInHistory)
              ? ('WATCH_ALERT' as const)
              : state.screen,
        currentQuestionIndex: 0,
        checklistAnswers: {},
        pendingCount: nextPendingCount,
      };
    }),
  setDiagnosisHistory: (history) => set({ diagnosisHistory: history }),
  setActiveDiagnosis: (diagnosis) => set({ activeDiagnosis: diagnosis }),
  setSelectedHistoryDiagnosis: (diagnosis) =>
    set({ selectedHistoryDiagnosis: diagnosis }),
  setSelectedHistoryDiagnosisId: (diagnosisId) =>
    set({ selectedHistoryDiagnosisId: diagnosisId }),
  setPendingCount: (count) => set({ pendingCount: count }),
  setHistoryLoading: (loading) => set({ historyLoading: loading }),
  startManualDiagnosisRequest: () =>
    set({
      manualDiagnosis: {
        status: 'starting',
        jobId: null,
        startedAt: null,
        suppressAutoResults: false,
      },
    }),
  markManualDiagnosisCollecting: (jobId) =>
    set({
      manualDiagnosis: {
        status: 'collecting',
        jobId,
        startedAt: new Date().toISOString(),
        suppressAutoResults: true,
      },
    }),
  completeManualDiagnosis: () =>
    set((state) => ({
      manualDiagnosis: {
        ...state.manualDiagnosis,
        status: 'completed',
        suppressAutoResults: false,
      },
    })),
  clearManualDiagnosis: () => set({ manualDiagnosis: initialManualDiagnosis }),
  openHistory: () => set({ screen: 'DIAGNOSIS_HISTORY' }),
  closeHistory: () => set({ screen: 'MAIN_DASHBOARD' }),
  startSelfCheck: () =>
    set((state) => ({
      screen: state.activeDiagnosis ? 'AI_SELF_CHECK' : state.screen,
      currentQuestionIndex: 0,
      checklistAnswers: {},
    })),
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
        activeDiagnosis: {
          ...state.activeDiagnosis,
          causes: rebalanceCauses(
            state.activeDiagnosis.causes,
            answer,
            state.currentQuestionIndex,
          ),
        },
        checklistAnswers: nextAnswers,
        currentQuestionIndex: allAnswered
          ? state.currentQuestionIndex
          : nextIndex,
        screen: allAnswered ? 'CHECK_COMPLETE' : 'AI_SELF_CHECK',
      };
    }),
  showResult: () => set({ screen: 'RESULT_GUIDE' }),
  dismissWatch: () =>
    set((state) => ({
      screen: 'MAIN_DASHBOARD',
      vehicleStatus:
        state.activeDiagnosis && !state.activeDiagnosis.reviewed
          ? 'WATCH'
          : 'NORMAL',
    })),
  resetToMain: () =>
    set((state) => ({
      vehicleStatus: state.diagnosisHistory[0]?.status ?? state.vehicleStatus,
      screen: 'MAIN_DASHBOARD',
      currentQuestionIndex: 0,
      checklistAnswers: {},
    })),
  markDiagnosisReviewedLocally: (diagnosisId) =>
    set((state) => {
      const activeDiagnosis =
        state.activeDiagnosis?.diagnosisId === diagnosisId
          ? { ...state.activeDiagnosis, reviewed: true }
          : state.activeDiagnosis;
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
        selectedHistoryDiagnosis,
        diagnosisHistory: nextHistory,
        pendingCount,
        vehicleStatus: pendingCount > 0 ? 'WATCH' : 'NORMAL',
      };
    }),
}));
