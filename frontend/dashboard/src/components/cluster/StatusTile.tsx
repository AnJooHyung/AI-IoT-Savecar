import type { VehicleStatus } from "../../types/telemetry";

type StatusTileProps = {
  status: VehicleStatus;
};

export const StatusTile = ({ status }: StatusTileProps) => {
  const watch = status === "WATCH";

  return (
    <div
      className={`rounded-[24px] border p-5 ${
        watch
          ? "border-amber-200/20 bg-amber-100/10"
          : "border-emerald-200/15 bg-emerald-100/8"
      }`}
    >
      <p className="text-xs uppercase tracking-[0.28em] text-zinc-500">Status</p>
      <p className={`mt-6 font-display text-3xl ${watch ? "text-amber-100" : "text-emerald-100"}`}>
        {status}
      </p>
    </div>
  );
};
