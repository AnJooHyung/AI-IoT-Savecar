import { ArrowRight, BadgeAlert, Wrench } from "lucide-react";
import type { SolutionGuide } from "../../types/diagnosis";
import { ActionButton } from "../common/ActionButton";
import { GlassPanel } from "../layout/GlassPanel";

type ResultCardProps = {
  solution: SolutionGuide;
  onSave: () => void;
  onReserve: () => void;
};

export const ResultCard = ({ solution, onSave, onReserve }: ResultCardProps) => (
  <GlassPanel className="flex h-full flex-col justify-between">
    <div className="space-y-6">
      <div>
        <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">현재 원인</p>
        <h3 className="mt-3 font-display text-4xl text-amber-100">
          {solution.primaryCause} 가능성 {solution.probability}%
        </h3>
      </div>
      <div className="grid gap-4">
        <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
          <p className="flex items-center gap-2 text-sm text-zinc-100">
            <ArrowRight size={16} className="text-amber-100" />
            행동 제안
          </p>
          <p className="mt-2 text-sm leading-6 text-zinc-300">{solution.drivingAdvice}</p>
        </div>
        <div className="grid grid-cols-2 gap-4">
          <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
            <p className="flex items-center gap-2 text-sm text-zinc-100">
              <Wrench size={16} className="text-amber-100" />
              점검
            </p>
            <p className="mt-2 text-sm text-zinc-300">{solution.recommendedInspection}</p>
            <p className="mt-2 text-xs text-zinc-500">{solution.maintenanceAdvice}</p>
          </div>
          <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
            <p className="flex items-center gap-2 text-sm text-zinc-100">
              <BadgeAlert size={16} className="text-amber-100" />
              예상 비용
            </p>
            <p className="mt-2 text-sm text-zinc-300">{solution.estimatedCost}</p>
          </div>
        </div>
      </div>
    </div>

    <div className="grid grid-cols-2 gap-3">
      <ActionButton variant="secondary" onClick={onSave}>
        진단 저장
      </ActionButton>
      <ActionButton onClick={onReserve}>정비 예약</ActionButton>
    </div>
  </GlassPanel>
);
