type ProgressBarProps = {
  value: number;
  max: number;
};

export const ProgressBar = ({ value, max }: ProgressBarProps) => {
  const percentage = Math.min(100, Math.round((value / max) * 100));

  return (
    <div className="space-y-2">
      <div className="flex items-center justify-between text-xs text-zinc-400">
        <span>진행률</span>
        <span>
          {value} / {max}
        </span>
      </div>
      <div className="h-2 rounded-full bg-white/6">
        <div
          className="h-full rounded-full bg-gradient-to-r from-amber-300/70 to-amber-100/90 transition-all duration-500"
          style={{ width: `${percentage}%` }}
        />
      </div>
    </div>
  );
};
