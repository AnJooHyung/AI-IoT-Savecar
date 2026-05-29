import type { DiagnosisRecordDetail } from "../../types/diagnosis";
import { EvidenceChips } from "../diagnosis/EvidenceChips";
import { ResultCard } from "../diagnosis/ResultCard";
import { GlassPanel } from "../layout/GlassPanel";

type ResultGuideScreenProps = {
  diagnosis: DiagnosisRecordDetail;
  primaryActionLabel?: string;
  onPrimaryAction?: () => void;
  secondaryActionLabel?: string;
  onSecondaryAction?: () => void;
};

export const ResultGuideScreen = ({
  diagnosis,
  primaryActionLabel,
  onPrimaryAction,
  secondaryActionLabel,
  onSecondaryAction,
}: ResultGuideScreenProps) => (
  <div className="flex h-full min-h-0 flex-col gap-5">
    <div className="rounded-[24px] border border-amber-100/10 bg-amber-100/[0.07] px-6 py-4">
      <p className="text-sm tracking-[0.12em] text-amber-100">
        {diagnosis.status === "NORMAL"
          ? `${diagnosis.status} | ${diagnosis.title} | 차량 상태가 정상 범위입니다. 평소처럼 주행해도 무방합니다.`
          : `${diagnosis.status} | ${diagnosis.title} 이상 가능성 ${diagnosis.anomalyProbability}%`}
      </p>
    </div>
    <div className="grid min-h-0 flex-1 gap-5 xl:grid-cols-[1.1fr_0.9fr]">
      <ResultCard
        status={diagnosis.status}
        solution={diagnosis.solution}
        primaryActionLabel={primaryActionLabel}
        onPrimaryAction={onPrimaryAction}
        secondaryActionLabel={secondaryActionLabel}
        onSecondaryAction={onSecondaryAction}
      />
      {diagnosis.status === "NORMAL" ? (
        <GlassPanel className="space-y-6">
          <div>
            <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
              상세 안내
            </p>
            <h3 className="mt-2 font-display text-2xl text-zinc-50">
              정상 상태 확인
            </h3>
          </div>
          <div className="rounded-[24px] border border-emerald-100/10 bg-emerald-100/[0.05] p-5">
            <p className="text-base leading-7 text-zinc-200">
              차량 상태가 정상 범위입니다. 평소처럼 주행해도 무방합니다.
            </p>
            <p className="mt-3 text-sm leading-6 text-zinc-400">
              최근 진단 기준으로 특이 이상은 확인되지 않았습니다. 동일한 증상이 반복되면
              다시 상태 진단을 요청해 주세요.
            </p>
          </div>
        </GlassPanel>
      ) : (
        <GlassPanel className="space-y-6">
          <div>
            <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
              이상 근거
            </p>
            <h3 className="mt-2 font-display text-2xl text-zinc-50">
              진단에 반영된 주요 신호
            </h3>
          </div>
          <EvidenceChips tags={diagnosis.solution.evidenceTags} />
          <div className="space-y-3 rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
            {diagnosis.evidence.map((item) => (
              <div
                key={item.id}
                className="flex items-center justify-between gap-4 text-sm"
              >
                <span className="text-zinc-200">{item.label}</span>
                <span className="text-amber-100">{item.value}</span>
              </div>
            ))}
          </div>
        </GlassPanel>
      )}
    </div>
  </div>
);
