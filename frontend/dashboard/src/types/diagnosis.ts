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
