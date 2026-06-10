export type EvidenceItem = {
  id: string;
  label: string;
  value: string;
  normalRange?: string;
  reason?: string;
};

export type DiagnosisStatus = "NORMAL" | "WATCH";
export type DiagnosisTriggerType = "AUTO" | "MANUAL";

export type CauseCandidate = {
  id: string;
  name: string;
  score: number;
  rank?: number;
  priorityScore?: number;
  severityScore?: number;
  suspicionScore?: number;
  reason?: string;
  evidence?: string[];
  checkItems?: string[];
};

export type ChecklistQuestion = {
  id: string;
  question: string;
};

export type ChecklistAnswer = "YES" | "NO" | "UNKNOWN";

export type SolutionGuide = {
  primaryCause: string;
  headlineScore: number;
  drivingAdvice: string;
  maintenanceAdvice: string;
  recommendedInspection: string;
  estimatedCost: string;
  evidenceTags: string[];
  actionItems?: string[];
  inspectionItems?: string[];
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

export type ManualDiagnosisResponse = {
  diagnosisType: string;
  status: string;
  userSymptom: string;
  summary: string;
  rankedCauses: CauseCandidate[];
  actionGuide: string[];
  needRepairShop: boolean;
  disclaimer: string;
};

export type ManualDiagnosisErrorResponse = {
  code: string;
  message: string;
  retryable: boolean;
};

export type ManualDiagnosisViewModel = {
  title: "수동진단 결과";
  summary: string;
  userSymptom: string;
  rankedCauses: CauseCandidate[];
  actionGuide: string[];
  disclaimer: string;
  needRepairShop: boolean;
};

export type DetailedDiagnosisCandidate = {
  code: string;
  label: string;
  probability?: number;
  score: number;
  rank?: number | null;
  priorityScore?: number | null;
  severityScore?: number | null;
  suspicionScore?: number | null;
  reason?: string | null;
  checkItems?: string[];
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
  primaryScenarioCode: string;
  primaryScenarioLabel: string;
  ecuCandidates: DetailedDiagnosisCandidate[];
  scenarioCandidates: DetailedDiagnosisCandidate[];
  questions: DetailedDiagnosisQuestion[];
  currentQuestion: DetailedDiagnosisQuestion | null;
  questionIndex: number;
  questionCount: number;
};

export type DetailedDiagnosisSessionPayload = {
  sessionId: string;
  diagnosisId: string;
  completed: boolean;
  reviewed: boolean;
  primaryScenarioCode: string;
  primaryScenarioLabel: string;
  ecuCandidates: DetailedDiagnosisCandidate[];
  scenarioCandidates: DetailedDiagnosisCandidate[];
  questions: DetailedDiagnosisQuestion[];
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
  primaryScenarioCode: string;
  primaryScenarioLabel: string;
  ecuCandidates: DetailedDiagnosisCandidate[];
  scenarioCandidates: DetailedDiagnosisCandidate[];
  questions: DetailedDiagnosisQuestion[];
  nextQuestion: DetailedDiagnosisQuestion | null;
  questionIndex: number;
  questionCount: number;
  finalResult: DetailedDiagnosisFinalResult | null;
};
