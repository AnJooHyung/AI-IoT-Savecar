type SpeedRpmCardProps = {
  speed: number;
  rpm: number;
};

export const SpeedRpmCard = ({ speed, rpm }: SpeedRpmCardProps) => (
  <div className="grid h-full grid-cols-2 gap-4">
    <div className="rounded-[24px] border border-white/10 bg-white/[0.035] p-5">
      <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">Speed</p>
      <div className="mt-5 flex items-end gap-3">
        <span className="font-display text-6xl leading-none text-zinc-50">{speed}</span>
        <span className="pb-2 text-sm text-zinc-400">km/h</span>
      </div>
    </div>
    <div className="rounded-[24px] border border-white/10 bg-white/[0.035] p-5">
      <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">RPM</p>
      <div className="mt-5 flex items-end gap-3">
        <span className="font-display text-6xl leading-none text-zinc-50">{rpm}</span>
        <span className="pb-2 text-sm text-zinc-400">rev/min</span>
      </div>
    </div>
  </div>
);
