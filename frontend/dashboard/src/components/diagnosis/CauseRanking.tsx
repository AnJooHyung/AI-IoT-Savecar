import type { CauseCandidate } from "../../types/diagnosis";

type CauseRankingProps = {
  causes: CauseCandidate[];
};

export const CauseRanking = ({ causes }: CauseRankingProps) => (
  <div className="space-y-3">
    {causes.map((cause, index) => (
      <div key={cause.id} className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
        <div className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="flex h-8 w-8 items-center justify-center rounded-full bg-white/6 text-xs text-zinc-300">
              {index + 1}
            </div>
            <p className="text-sm text-zinc-100">{cause.name}</p>
          </div>
          <p className="text-sm text-amber-100">{cause.probability}%</p>
        </div>
      </div>
    ))}
  </div>
);
