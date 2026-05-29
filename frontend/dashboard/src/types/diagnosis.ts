export type EvidenceItem = {
  id: string;
  label: string;
  value: string;
  normalRange?: string;
  reason: string;
};

export type DiagnosisStatus = "NORMAL" | "WATCH";
export type DiagnosisTriggerType = "AUTO" | "MANUAL";

export type CauseCandidate = {
  id: string;
  name: string;
  probability: number;
};

export type ChecklistQuestion = {
  id: string;
  question: string;
};

export type ChecklistAnswer = "YES" | "NO" | "UNKNOWN";

export type SolutionGuide = {
  primaryCause: string;
  probability: number;
  drivingAdvice: string;
  maintenanceAdvice: string;
  recommendedInspection: string;
  estimatedCost: string;
  evidenceTags: string[];
};

type DiagnosisContent = {
  status: DiagnosisStatus;
  triggerType: DiagnosisTriggerType;
  jobId?: string;
  title: string;
  anomalyProbability: number;
  message: string;
  evidence: EvidenceItem[];
  causes: CauseCandidate[];
  checklist: ChecklistQuestion[];
  solution: SolutionGuide;
};

export type DiagnosisPayload = DiagnosisContent & {
  diagnosisId: string;
  detectedAt: string;
  reviewed: boolean;
};

export type DiagnosisRecordSummary = DiagnosisContent & {
  diagnosisId: string;
  detectedAt: string;
  reviewed: boolean;
  status: DiagnosisStatus;
};

export type DiagnosisRecordDetail = DiagnosisPayload;

export type PendingDiagnosisCount = {
  count: number;
};

export type ManualDiagnosisJob = {
  jobId: string;
  status: "STARTED";
};

export type DetailedDiagnosisCandidate = {
  code: string;
  label: string;
  probability: number;
};

export type DetailedDiagnosisQuestion = {
  id: string;
  text: string;
  choices: ChecklistAnswer[];
};

export type DetailedDiagnosisFinalResult = {
  finalScenario: string;
  finalScenarioLabel: string;
  finalSummary: string;
  driverExplanation: string;
  recommendedActions: string[];
  estimatedCost: string;
};

export type DetailedDiagnosisStartPayload = {
  sessionId: string;
  diagnosisId: string;
  reviewed: boolean;
  ecuCandidates: DetailedDiagnosisCandidate[];
  scenarioCandidates: DetailedDiagnosisCandidate[];
  currentQuestion: DetailedDiagnosisQuestion | null;
  questionIndex: number;
  questionCount: number;
};

export type DetailedDiagnosisSessionPayload = {
  sessionId: string;
  diagnosisId: string;
  completed: boolean;
  reviewed: boolean;
  ecuCandidates: DetailedDiagnosisCandidate[];
  scenarioCandidates: DetailedDiagnosisCandidate[];
  currentQuestion: DetailedDiagnosisQuestion | null;
  questionIndex: number;
  questionCount: number;
  finalResult: DetailedDiagnosisFinalResult | null;
};

export type DetailedDiagnosisAnswerPayload = {
  completed: boolean;
  sessionId: string;
  diagnosisId: string;
  reviewed: boolean;
  ecuCandidates: DetailedDiagnosisCandidate[];
  scenarioCandidates: DetailedDiagnosisCandidate[];
  nextQuestion: DetailedDiagnosisQuestion | null;
  questionIndex: number;
  questionCount: number;
  finalResult: DetailedDiagnosisFinalResult | null;
};
