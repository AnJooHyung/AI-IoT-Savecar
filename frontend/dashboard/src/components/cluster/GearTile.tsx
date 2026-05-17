import type { Gear } from "../../types/telemetry";

type GearTileProps = {
  gear: Gear;
};

export const GearTile = ({ gear }: GearTileProps) => (
  <div className="rounded-[24px] border border-white/10 bg-white/[0.035] p-5">
    <p className="text-xs uppercase tracking-[0.28em] text-zinc-500">Gear</p>
    <p className="mt-6 font-display text-3xl text-zinc-100">{gear}</p>
  </div>
);
