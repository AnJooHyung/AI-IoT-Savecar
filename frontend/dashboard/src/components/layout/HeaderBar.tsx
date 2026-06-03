import { Activity, BellRing } from "lucide-react";
import { useCurrentTime } from "../../hooks/useCurrentTime";
import type { ConnectionStatus, VehicleStatus } from "../../types/telemetry";
import { StatusBadge } from "../common/StatusBadge";

type HeaderBarProps = {
  status: VehicleStatus;
  connectionStatus: ConnectionStatus;
};

const connectionLabels: Record<ConnectionStatus, string> = {
  idle: "연결 대기",
  connecting: "서버 연결 중",
  connected: "실시간 연결",
  error: "연결 오류",
};

export const HeaderBar = ({ status, connectionStatus }: HeaderBarProps) => {
  const currentTime = useCurrentTime();

  return (
    <header className="flex items-center justify-between rounded-[26px] border border-white/10 bg-white/[0.035] px-6 py-4 backdrop-blur-xl">
      <div className="flex items-center gap-4">
        <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-white/12 to-white/4 text-amber-100">
          <Activity size={22} />
        </div>
        <div>
          <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
            Save Car IVI
          </p>
          <h1 className="font-display text-lg text-zinc-100">
            AI 차량 예지보전 대시보드
          </h1>
        </div>
      </div>
      <div className="flex items-center gap-4">
        <StatusBadge status={status} />
        <div className="rounded-2xl border border-white/10 bg-white/[0.03] px-4 py-2 text-sm text-zinc-200">
          {connectionLabels[connectionStatus]}
        </div>
        <div className="flex items-center gap-2 rounded-2xl border border-white/10 bg-white/[0.03] px-4 py-2">
          <BellRing size={16} className="text-amber-100" />
          <span className="text-sm text-zinc-200">{currentTime}</span>
        </div>
      </div>
    </header>
  );
};
