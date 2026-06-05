import { ArrowRight, BadgeAlert, Wrench } from "lucide-react";
import type { CauseCandidate, SolutionGuide } from "../../types/diagnosis";
import { formatSeverityLabel } from "../../utils/diagnosisDisplay";
import { ActionButton } from "../common/ActionButton";
import { GlassPanel } from "../layout/GlassPanel";

type ResultCardProps = {
  solution: SolutionGuide;
  primaryCause?: CauseCandidate;
  primaryActionLabel?: string;
  onPrimaryAction?: () => void;
  secondaryActionLabel?: string;
  onSecondaryAction?: () => void;
};

const renderBulletList = (items: string[]) => (
  <ul className="mt-2 space-y-2 text-sm leading-6 text-zinc-300">
    {items.map((item, index) => (
      <li key={`${item}-${index}`} className="flex gap-2">
        <span className="mt-[0.45rem] h-1.5 w-1.5 shrink-0 rounded-full bg-amber-100" />
        <span>{item}</span>
      </li>
    ))}
  </ul>
);

export const ResultCard = ({
  solution,
  primaryCause,
  primaryActionLabel,
  onPrimaryAction,
  secondaryActionLabel,
  onSecondaryAction,
}: ResultCardProps) => {
  const actionItems =
    solution.actionItems && solution.actionItems.length > 0
      ? solution.actionItems
      : solution.maintenanceAdvice
        ? solution.maintenanceAdvice.split(" / ").filter(Boolean)
        : [];
  const inspectionItems =
    solution.inspectionItems && solution.inspectionItems.length > 0
      ? solution.inspectionItems
      : solution.recommendedInspection
        ? solution.recommendedInspection.split(" / ").filter(Boolean)
        : [];

  return (
    <GlassPanel className="flex h-full min-h-0 flex-col">
      <div className="shrink-0">
        <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">
          AI 예측 원인
        </p>
        <h3 className="mt-3 font-display text-3xl text-amber-100">
          {solution.primaryCause}
        </h3>
        <div className="mt-4 grid grid-cols-2 gap-3">
          <div className="rounded-[20px] border border-white/8 bg-white/[0.03] p-3">
            <p className="text-xs text-zinc-500">AI 예측 점수</p>
            <p className="mt-2 text-base text-zinc-100">
              {Math.round(
                primaryCause?.priorityScore ??
                  primaryCause?.score ??
                  solution.headlineScore,
              )}
            </p>
          </div>
          <div className="rounded-[20px] border border-white/8 bg-white/[0.03] p-3">
            <p className="text-xs text-zinc-500">AI 예측 심각도</p>
            <p className="mt-2 text-base text-zinc-100">
              {formatSeverityLabel(
                primaryCause?.severityScore ?? solution.headlineScore,
              )}
            </p>
          </div>
        </div>
        {primaryCause?.reason ? (
          <p className="mt-4 text-sm leading-6 text-zinc-400">
            {primaryCause.reason}
          </p>
        ) : null}
      </div>

      <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
        <div className="grid gap-4">
          <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
            <p className="flex items-center gap-2 text-sm text-zinc-100">
              <ArrowRight size={16} className="text-amber-100" />
              주행 안내
            </p>
            <p className="mt-2 text-sm leading-6 text-zinc-300">
              {solution.drivingAdvice}
            </p>
          </div>

          <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
            <p className="flex items-center gap-2 text-sm text-zinc-100">
              <Wrench size={16} className="text-amber-100" />
              권장 조치
            </p>
            {actionItems.length > 0 ? (
              renderBulletList(actionItems)
            ) : (
              <p className="mt-2 text-sm leading-6 text-zinc-300">
                {solution.maintenanceAdvice}
              </p>
            )}
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
              <p className="flex items-center gap-2 text-sm text-zinc-100">
                <Wrench size={16} className="text-amber-100" />
                점검 항목
              </p>
              {inspectionItems.length > 0 ? (
                renderBulletList(inspectionItems)
              ) : (
                <p className="mt-2 text-sm text-zinc-300">
                  {solution.recommendedInspection}
                </p>
              )}
            </div>
            <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
              <p className="flex items-center gap-2 text-sm text-zinc-100">
                <BadgeAlert size={16} className="text-amber-100" />
                예상 비용
              </p>
              <p className="mt-2 text-sm text-zinc-300">
                {solution.estimatedCost}
              </p>
            </div>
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
  );
};
