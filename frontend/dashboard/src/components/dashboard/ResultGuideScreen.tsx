import type { DiagnosisPayload } from "../../types/diagnosis";
import { EvidenceChips } from "../diagnosis/EvidenceChips";
import { ResultCard } from "../diagnosis/ResultCard";
import { GlassPanel } from "../layout/GlassPanel";

type ResultGuideScreenProps = {
  diagnosis: DiagnosisPayload;
  onSave: () => void;
  onReserve: () => void;
};

export const ResultGuideScreen = ({
  diagnosis,
  onSave,
  onReserve,
}: ResultGuideScreenProps) => (
  <div className="flex h-full flex-col gap-5">
    <div className="rounded-[24px] border border-amber-100/10 bg-amber-100/[0.07] px-6 py-4">
      <p className="text-sm tracking-[0.12em] text-amber-100">
        WATCH | {diagnosis.title} 이상 가능성 72%
      </p>
    </div>
    <div className="grid flex-1 gap-5 xl:grid-cols-[1.1fr_0.9fr]">
      <ResultCard solution={diagnosis.solution} onSave={onSave} onReserve={onReserve} />
      <GlassPanel className="space-y-6">
        <div>
          <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">이상 근거</p>
          <h3 className="mt-2 font-display text-2xl text-zinc-50">판단에 반영된 주요 신호</h3>
        </div>
        <EvidenceChips tags={diagnosis.solution.evidenceTags} />
        <div className="space-y-3 rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
          {diagnosis.evidence.map((item) => (
            <div key={item.id} className="flex items-center justify-between gap-4 text-sm">
              <span className="text-zinc-200">{item.label}</span>
              <span className="text-amber-100">{item.value}</span>
            </div>
          ))}
        </div>
      </GlassPanel>
    </div>
  </div>
);
