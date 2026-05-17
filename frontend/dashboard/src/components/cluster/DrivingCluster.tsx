import type { LightTelemetry, VehicleStatus } from "../../types/telemetry";
import { GlassPanel } from "../layout/GlassPanel";
import { GearTile } from "./GearTile";
import { SpeedRpmCard } from "./SpeedRpmCard";
import { StatusTile } from "./StatusTile";

type DrivingClusterProps = {
  telemetry: LightTelemetry;
  status: VehicleStatus;
};

export const DrivingCluster = ({ telemetry, status }: DrivingClusterProps) => (
  <GlassPanel className="flex h-full flex-col gap-4">
    <div>
      <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">Driving Cluster</p>
      <h2 className="mt-2 font-display text-2xl text-zinc-50">Compact Drive View</h2>
    </div>
    <div className="grid flex-1 grid-cols-[1.7fr_0.7fr] gap-4">
      <SpeedRpmCard speed={telemetry.speed} rpm={telemetry.rpm} />
      <div className="grid gap-4">
        <StatusTile status={status} />
        <GearTile gear={telemetry.gear} />
      </div>
    </div>
  </GlassPanel>
);
