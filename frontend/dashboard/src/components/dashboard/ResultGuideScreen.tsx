import type { DiagnosisRecordDetail } from "../../types/diagnosis";
import { ActionButton } from "../common/ActionButton";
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

const toEvidenceValue = (value: string) =>
  /^\d+$/.test(value) ? `${value}위` : value;

export const ResultGuideScreen = ({
  diagnosis,
  primaryActionLabel,
  onPrimaryAction,
  secondaryActionLabel,
  onSecondaryAction,
}: ResultGuideScreenProps) => {
  if (diagnosis.status === "NORMAL") {
    return (
      <div className="flex h-full min-h-0 flex-col gap-5">
        <div className="rounded-[24px] border border-emerald-100/12 bg-emerald-100/[0.07] px-6 py-4">
          <p className="text-sm tracking-[0.12em] text-emerald-100">
            {`${diagnosis.status} | ${diagnosis.title} | 차량 상태가 정상 범위입니다. 평소처럼 주행해도 무방합니다.`}
          </p>
        </div>
        <GlassPanel className="flex h-full min-h-0 flex-col">
          <div className="shrink-0">
            <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
              차량 상태
            </p>
            <h3 className="mt-3 font-display text-4xl text-emerald-100">
              정상 상태
            </h3>
          </div>
          <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
            <div className="space-y-4">
              <div className="rounded-[24px] border border-emerald-100/10 bg-emerald-100/[0.05] p-5">
                <p className="text-base leading-7 text-zinc-200">
                  차량 상태가 정상 범위입니다. 평소처럼 주행해도 무방합니다.
                </p>
                <p className="mt-3 text-sm leading-6 text-zinc-400">
                  최근 진단 기준으로 특이 이상은 확인되지 않았습니다. 동일한
                  증상이 반복되면 다시 상태 진단을 요청해 주세요.
                </p>
              </div>
              <div className="rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
                <p className="text-sm text-zinc-100">유지보수 안내</p>
                <p className="mt-3 text-sm leading-6 text-zinc-400">
                  {diagnosis.solution.maintenanceAdvice}
                </p>
              </div>
            </div>
          </div>
          {primaryActionLabel || secondaryActionLabel ? (
            <div
              className={`mt-8 shrink-0 grid gap-3 ${
                primaryActionLabel && secondaryActionLabel
                  ? "grid-cols-2"
                  : "grid-cols-1"
              }`}
            >
              {primaryActionLabel ? (
                <ActionButton
                  variant={secondaryActionLabel ? "secondary" : "primary"}
                  onClick={onPrimaryAction}
                >
                  {primaryActionLabel}
                </ActionButton>
              ) : null}
              {secondaryActionLabel ? (
                <ActionButton onClick={onSecondaryAction}>
                  {secondaryActionLabel}
                </ActionButton>
              ) : null}
            </div>
          ) : null}
        </GlassPanel>
      </div>
    );
  }

  const primaryCause = diagnosis.causes[0];
  const rankingTags =
    diagnosis.causes.length > 0
      ? [
          "AI 예측",
          ...diagnosis.causes
            .slice(0, 2)
            .map((cause, index) => `${index + 1}순위: ${cause.name}`),
        ]
      : diagnosis.solution.evidenceTags;

  return (
    <div className="flex h-full min-h-0 flex-col gap-5">
      <div className="rounded-[24px] border border-amber-100/10 bg-amber-100/[0.07] px-6 py-4">
        <p className="text-sm tracking-[0.12em] text-amber-100">
          {`${diagnosis.status} | ${diagnosis.title} | AI 예측 심각도 ${
            primaryCause?.severityScore ?? diagnosis.anomalyProbability
          }`}
        </p>
      </div>
      <div className="grid min-h-0 flex-1 gap-5 xl:grid-cols-[1.1fr_0.9fr]">
        <ResultCard
          solution={diagnosis.solution}
          primaryCause={primaryCause}
          primaryActionLabel={primaryActionLabel}
          onPrimaryAction={onPrimaryAction}
          secondaryActionLabel={secondaryActionLabel}
          onSecondaryAction={onSecondaryAction}
        />
        <GlassPanel className="space-y-6">
          <div>
            <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
              이상 근거
            </p>
            <h3 className="mt-2 font-display text-2xl text-zinc-50">
              진단에 반영된 주요 신호
            </h3>
          </div>
          <EvidenceChips tags={rankingTags} />
          <div className="space-y-3 rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
            {diagnosis.evidence.map((item) => (
              <div
                key={item.id}
                className="flex items-center justify-between gap-4 text-sm"
              >
                <span className="text-zinc-200">{item.label}</span>
                <span className="text-amber-100">
                  {toEvidenceValue(item.value)}
                </span>
              </div>
            ))}
          </div>
        </GlassPanel>
      </div>
    </div>
  );
};
