import { AlertTriangle } from "lucide-react";
import type { DiagnosisPayload } from "../../types/diagnosis";
import type { LightTelemetry } from "../../types/telemetry";
import { ActionButton } from "../common/ActionButton";
import { DrivingCluster } from "../cluster/DrivingCluster";
import { GlassPanel } from "../layout/GlassPanel";

type WatchAlertScreenProps = {
  telemetry: LightTelemetry;
  diagnosis: DiagnosisPayload;
  onDismiss: () => void;
  onProceed: () => void;
};

export const WatchAlertScreen = ({
  telemetry,
  diagnosis,
  onDismiss,
  onProceed,
}: WatchAlertScreenProps) => (
  <div className="grid h-full gap-5 xl:grid-cols-[1.2fr_0.8fr]">
    <DrivingCluster telemetry={telemetry} status="WATCH" />
    <GlassPanel className="flex h-full flex-col justify-between border-amber-100/15 bg-amber-100/[0.07]">
      <div className="space-y-5">
        <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-amber-100/10 text-amber-100">
          <AlertTriangle size={22} />
        </div>
        <div>
          <p className="text-xs uppercase tracking-[0.32em] text-amber-100/70">Watch Detection</p>
          <h2 className="mt-3 font-display text-3xl text-amber-50">WATCH 이상 감지</h2>
        </div>
        <div className="space-y-3 rounded-[24px] border border-amber-100/10 bg-black/10 p-5">
          <p className="text-2xl text-amber-100">{diagnosis.title} 이상 가능성 68%</p>
          <p className="text-sm leading-7 text-zinc-200">{diagnosis.message}</p>
        </div>
      </div>
      <div className="grid grid-cols-2 gap-3">
        <ActionButton variant="ghost" onClick={onDismiss}>
          나중에
        </ActionButton>
        <ActionButton onClick={onProceed}>상세점검</ActionButton>
      </div>
    </GlassPanel>
  </div>
);
