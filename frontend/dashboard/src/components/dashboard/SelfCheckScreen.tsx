import { AnimatePresence, motion } from "framer-motion";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { useState } from "react";
import type {
  ChecklistAnswer,
  DiagnosisRecordDetail,
} from "../../types/diagnosis";
import { CauseRanking } from "../diagnosis/CauseRanking";
import { EvidenceList } from "../diagnosis/EvidenceList";
import { SelfCheckCard } from "../diagnosis/SelfCheckCard";
import { GlassPanel } from "../layout/GlassPanel";

type SelfCheckScreenProps = {
  diagnosis: DiagnosisRecordDetail;
  currentQuestionIndex: number;
  onAnswer: (questionId: string, answer: ChecklistAnswer) => void;
};

const toPredictedLabel = (value: string) =>
  value.startsWith("AI 예측 ") ? value : `AI 예측 ${value}`;

export const SelfCheckScreen = ({
  diagnosis,
  currentQuestionIndex,
  onAnswer,
}: SelfCheckScreenProps) => {
  const question =
    diagnosis.checklist[currentQuestionIndex] ??
    diagnosis.checklist[0] ?? {
      id: "fallback-check",
      question: "상세 점검 질문을 불러오는 중입니다. 잠시 후 다시 확인해 주세요.",
    };
  const [activeInsight, setActiveInsight] = useState<"evidence" | "causes">(
    "evidence",
  );
  const showingEvidence = activeInsight === "evidence";
  const primaryCause = diagnosis.causes[0];

  return (
    <div className="flex h-full min-h-0 flex-col gap-5">
      <div className="rounded-[24px] border border-amber-100/10 bg-amber-100/[0.07] px-6 py-4">
        <p className="text-sm tracking-[0.12em] text-amber-100">
          WATCH | {toPredictedLabel(diagnosis.title)} | AI 예측 심각도{" "}
          {primaryCause?.severityScore ?? diagnosis.anomalyProbability}
        </p>
      </div>
      <div className="grid min-h-0 flex-1 gap-5 xl:grid-cols-[1fr_0.78fr]">
        <GlassPanel className="flex h-full min-h-0 flex-col gap-5 overflow-hidden">
          <div className="shrink-0 flex items-start justify-between gap-4">
            <div>
              <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
                {showingEvidence ? "감지 근거" : "원인 후보 분석"}
              </p>
              <h3 className="mt-2 font-display text-2xl text-zinc-50">
                {showingEvidence
                  ? "센서 이상 징후 순위"
                  : "AI 원인 후보 분석"}
              </h3>
            </div>
            <button
              type="button"
              aria-label={
                showingEvidence ? "원인 후보 분석 보기" : "센서 이상 징후 보기"
              }
              onClick={() =>
                setActiveInsight(showingEvidence ? "causes" : "evidence")
              }
              className="flex h-11 w-11 items-center justify-center rounded-2xl border border-white/10 bg-white/[0.04] text-zinc-200 transition hover:bg-white/[0.08]"
            >
              {showingEvidence ? (
                <ChevronRight size={18} />
              ) : (
                <ChevronLeft size={18} />
              )}
            </button>
          </div>

          <div className="min-h-0 flex-1 overflow-y-auto pr-1">
            <AnimatePresence mode="wait">
              <motion.div
                key={activeInsight}
                initial={{ opacity: 0, x: showingEvidence ? -14 : 14 }}
                animate={{ opacity: 1, x: 0 }}
                exit={{ opacity: 0, x: showingEvidence ? 14 : -14 }}
                transition={{ duration: 0.22, ease: "easeOut" }}
                className="h-full"
              >
                {showingEvidence ? (
                  <EvidenceList evidence={diagnosis.evidence} />
                ) : (
                  <CauseRanking causes={diagnosis.causes} />
                )}
              </motion.div>
            </AnimatePresence>
          </div>
        </GlassPanel>
        <SelfCheckCard
          question={question}
          currentIndex={currentQuestionIndex}
          total={diagnosis.checklist.length}
          onAnswer={(answer) => onAnswer(question.id, answer)}
        />
      </div>
    </div>
  );
};
