import { FileClock, SearchCheck } from "lucide-react";
import type { DiagnosisPayload } from "../../types/diagnosis";
import type { LightTelemetry, VehicleStatus } from "../../types/telemetry";
import { ActionButton } from "../common/ActionButton";
import { DrivingCluster } from "../cluster/DrivingCluster";
import { GlassPanel } from "../layout/GlassPanel";

type MainDashboardScreenProps = {
  telemetry: LightTelemetry;
  vehicleStatus: VehicleStatus;
  diagnosis: DiagnosisPayload | null;
  onCheckStatus: () => void;
  onOpenHistory: () => void;
};

export const MainDashboardScreen = ({
  telemetry,
  vehicleStatus,
  diagnosis,
  onCheckStatus,
  onOpenHistory,
}: MainDashboardScreenProps) => (
  <div className="grid h-full gap-5 xl:grid-cols-[1.2fr_0.8fr]">
    <DrivingCluster telemetry={telemetry} status={vehicleStatus} />
    <GlassPanel className="flex h-full flex-col justify-between">
      <div className="space-y-5">
        <div>
          <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">Vehicle Overview</p>
          <h2 className="mt-3 font-display text-3xl text-zinc-50">차량 상태 정상</h2>
        </div>
        <p className="text-sm leading-7 text-zinc-300">
          {diagnosis
            ? "최근 주행 데이터에서 특이 패턴은 완만하지만, 이전 진단 내역이 유지되어 관찰 상태를 계속 반영합니다."
            : "최근 주행 데이터에서 특이 패턴이 감지되지 않았습니다."}
        </p>
        <div className="rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-white/6">
              <FileClock size={18} className="text-amber-100" />
            </div>
            <div>
              <p className="text-sm text-zinc-100">미점검 내역 1건</p>
              <p className="mt-1 text-xs text-zinc-500">냉각계통 이상 가능성 관련 후속 확인 대기</p>
            </div>
          </div>
        </div>
      </div>
      <div className="grid grid-cols-2 gap-3">
        <ActionButton variant="secondary" onClick={onCheckStatus}>
          <span className="inline-flex items-center gap-2">
            <SearchCheck size={16} />
            상태 점검
          </span>
        </ActionButton>
        <ActionButton variant="ghost" onClick={onOpenHistory}>
          전체 내역
        </ActionButton>
      </div>
    </GlassPanel>
  </div>
);
