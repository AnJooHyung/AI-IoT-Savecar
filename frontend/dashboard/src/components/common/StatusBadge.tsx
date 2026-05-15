import { ShieldAlert, ShieldCheck } from "lucide-react";
import type { VehicleStatus } from "../../types/telemetry";

type StatusBadgeProps = {
  status: VehicleStatus;
};

export const StatusBadge = ({ status }: StatusBadgeProps) => {
  const watch = status === "WATCH";

  return (
    <div
      className={`inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs tracking-[0.18em] ${
        watch
          ? "border-amber-200/25 bg-amber-200/10 text-amber-100"
          : "border-emerald-200/20 bg-emerald-200/10 text-emerald-100"
      }`}
    >
      {watch ? <ShieldAlert size={14} /> : <ShieldCheck size={14} />}
      <span>{status}</span>
    </div>
  );
};
