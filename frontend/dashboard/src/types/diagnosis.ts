export type EvidenceItem = {
  id: string;
  label: string;
  value: string;
  normalRange?: string;
  reason: string;
};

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

export type DiagnosisPayload = {
  status: "NORMAL" | "WATCH";
  title: string;
  anomalyProbability: number;
  message: string;
  evidence: EvidenceItem[];
  causes: CauseCandidate[];
  checklist: ChecklistQuestion[];
  solution: SolutionGuide;
};
