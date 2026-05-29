import { ArrowRight, BadgeAlert, Wrench } from "lucide-react";
import type { DiagnosisStatus, SolutionGuide } from "../../types/diagnosis";
import { ActionButton } from "../common/ActionButton";
import { GlassPanel } from "../layout/GlassPanel";

type ResultCardProps = {
  status: DiagnosisStatus;
  solution: SolutionGuide;
  primaryActionLabel?: string;
  onPrimaryAction?: () => void;
  secondaryActionLabel?: string;
  onSecondaryAction?: () => void;
};

export const ResultCard = ({
  status,
  solution,
  primaryActionLabel,
  onPrimaryAction,
  secondaryActionLabel,
  onSecondaryAction,
}: ResultCardProps) => (
  <GlassPanel className="flex h-full min-h-0 flex-col">
    {status === "NORMAL" ? (
      <>
        <div className="shrink-0">
          <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">
            차량 상태
          </p>
          <h3 className="mt-3 font-display text-4xl text-emerald-100">
            정상 상태
          </h3>
        </div>
        <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
          <div className="rounded-[22px] border border-emerald-100/10 bg-emerald-100/[0.05] p-5">
            <p className="flex items-center gap-2 text-sm text-zinc-100">
              <ArrowRight size={16} className="text-emerald-100" />
              안내
            </p>
            <p className="mt-3 text-base leading-7 text-zinc-200">
              차량 상태가 정상 상태입니다. 평소처럼 주행해도 무방합니다.
            </p>
            <p className="mt-3 text-sm leading-6 text-zinc-400">
              {solution.maintenanceAdvice}
            </p>
          </div>
        </div>
      </>
    ) : (
      <>
        <div className="shrink-0">
          <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">
            현재 원인
          </p>
          <h3 className="mt-3 font-display text-3xl text-amber-100">
            {solution.primaryCause} 가능성 {solution.probability}%
          </h3>
        </div>
        <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
          <div className="grid gap-4">
            <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
              <p className="flex items-center gap-2 text-sm text-zinc-100">
                <ArrowRight size={16} className="text-amber-100" />
                주행 제안
              </p>
              <p className="mt-2 text-sm leading-6 text-zinc-300">
                {solution.drivingAdvice}
              </p>
            </div>
            <div className="grid grid-cols-2 gap-4">
              <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
                <p className="flex items-center gap-2 text-sm text-zinc-100">
                  <Wrench size={16} className="text-amber-100" />
                  점검
                </p>
                <p className="mt-2 text-sm text-zinc-300">
                  {solution.recommendedInspection}
                </p>
                <p className="mt-2 text-xs text-zinc-500">
                  {solution.maintenanceAdvice}
                </p>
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
      </>
    )}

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
