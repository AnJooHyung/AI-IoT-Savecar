import type { CauseCandidate } from "../../types/diagnosis";

type CauseRankingProps = {
  causes: CauseCandidate[];
};

const toPredictedLabel = (value: string) =>
  value.startsWith("AI 예측 ") ? value : `AI 예측 ${value}`;

export const CauseRanking = ({ causes }: CauseRankingProps) => (
  <div className="space-y-3">
    {causes.map((cause, index) => (
      <div
        key={cause.id}
        className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4"
      >
        <div className="flex items-start justify-between gap-4">
          <div className="min-w-0">
            <div className="flex items-center gap-3">
              <div className="flex h-8 w-8 items-center justify-center rounded-full bg-white/6 text-xs text-zinc-300">
                {cause.rank ?? index + 1}
              </div>
              <p className="text-sm text-zinc-100">
                {toPredictedLabel(cause.name)}
              </p>
            </div>
            {cause.reason ? (
              <p className="mt-3 text-xs leading-6 text-zinc-400">
                {cause.reason}
              </p>
            ) : null}
          </div>
          <div className="shrink-0 text-right">
            <p className="text-sm text-amber-100">
              AI 예측 점수 {Math.round(cause.priorityScore ?? cause.score)}
            </p>
            <p className="mt-1 text-xs text-zinc-500">
              AI 예측 심각도 {Math.round(cause.severityScore ?? cause.score)}
            </p>
          </div>
        </div>
      </div>
    ))}
  </div>
);
