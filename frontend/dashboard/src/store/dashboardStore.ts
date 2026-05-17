import { create } from "zustand";
import type {
  CauseCandidate,
  ChecklistAnswer,
  DiagnosisPayload,
} from "../types/diagnosis";
import type { DashboardScreen, LightTelemetry, VehicleStatus } from "../types/telemetry";

type DashboardStore = {
  vehicleStatus: VehicleStatus;
  screen: DashboardScreen;
  telemetry: LightTelemetry;
  diagnosis: DiagnosisPayload | null;
  currentQuestionIndex: number;
  checklistAnswers: Record<string, ChecklistAnswer>;
  updateTelemetry: (telemetry: Partial<LightTelemetry>) => void;
  syncStatus: (status: VehicleStatus, diagnosis: DiagnosisPayload | null) => void;
  receiveDiagnosis: (diagnosis: DiagnosisPayload) => void;
  startSelfCheck: () => void;
  answerQuestion: (questionId: string, answer: ChecklistAnswer) => void;
  showResult: () => void;
  dismissWatch: () => void;
  resetToMain: () => void;
};

const initialTelemetry: LightTelemetry = {
  speed: 0,
  rpm: 820,
  gear: "P",
};

const normalizeProbabilities = (candidates: CauseCandidate[]) => {
  const total = candidates.reduce((sum, item) => sum + item.probability, 0);
  if (total === 0) {
    return candidates;
  }

  const normalized = candidates.map((candidate, index) => {
    if (index === candidates.length - 1) {
      const used = candidates
        .slice(0, -1)
        .reduce((sum, item) => sum + Math.round((item.probability / total) * 100), 0);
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

export const useDashboardStore = create<DashboardStore>((set) => ({
  vehicleStatus: "NORMAL",
  screen: "MAIN_DASHBOARD",
  telemetry: initialTelemetry,
  diagnosis: null,
  currentQuestionIndex: 0,
  checklistAnswers: {},
  updateTelemetry: (telemetry) =>
    set((state) => ({
      telemetry: {
        ...state.telemetry,
        ...telemetry,
      },
    })),
  syncStatus: (status, diagnosis) =>
    set((state) => ({
      vehicleStatus: status,
      diagnosis,
      screen: status === "WATCH" && diagnosis ? (state.screen === "RESULT_GUIDE" ? "RESULT_GUIDE" : "WATCH_ALERT") : "MAIN_DASHBOARD",
      currentQuestionIndex: status === "WATCH" && diagnosis ? state.currentQuestionIndex : 0,
      checklistAnswers: status === "WATCH" && diagnosis ? state.checklistAnswers : {},
    })),
  receiveDiagnosis: (diagnosis) =>
    set({
      diagnosis,
      vehicleStatus: diagnosis.status,
      screen: diagnosis.status === "WATCH" ? "WATCH_ALERT" : "MAIN_DASHBOARD",
      currentQuestionIndex: 0,
      checklistAnswers: {},
    }),
  startSelfCheck: () =>
    set((state) => ({
      screen: state.diagnosis ? "AI_SELF_CHECK" : state.screen,
      currentQuestionIndex: 0,
      checklistAnswers: {},
    })),
  answerQuestion: (questionId, answer) =>
    set((state) => {
      if (!state.diagnosis) {
        return state;
      }

      const nextAnswers = {
        ...state.checklistAnswers,
        [questionId]: answer,
      };
      const nextIndex = state.currentQuestionIndex + 1;
      const allAnswered = nextIndex >= state.diagnosis.checklist.length;

      return {
        diagnosis: {
          ...state.diagnosis,
          causes: rebalanceCauses(state.diagnosis.causes, answer, state.currentQuestionIndex),
        },
        checklistAnswers: nextAnswers,
        currentQuestionIndex: allAnswered ? state.currentQuestionIndex : nextIndex,
        screen: allAnswered ? "CHECK_COMPLETE" : "AI_SELF_CHECK",
      };
    }),
  showResult: () => set({ screen: "RESULT_GUIDE" }),
  dismissWatch: () =>
    set((state) => ({
      screen: "MAIN_DASHBOARD",
      vehicleStatus: state.diagnosis ? "WATCH" : "NORMAL",
    })),
  resetToMain: () =>
    set({
      vehicleStatus: "NORMAL",
      screen: "MAIN_DASHBOARD",
      diagnosis: null,
      currentQuestionIndex: 0,
      checklistAnswers: {},
    }),
}));
