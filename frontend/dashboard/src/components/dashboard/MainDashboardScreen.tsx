import { FileClock, SearchCheck } from "lucide-react";
import type { DiagnosisRecordSummary } from "../../types/diagnosis";
import type { LightTelemetry, VehicleStatus } from "../../types/telemetry";
import { ActionButton } from "../common/ActionButton";
import { DrivingCluster } from "../cluster/DrivingCluster";
import { GlassPanel } from "../layout/GlassPanel";

type ManualDiagnosisViewState = {
  status: "idle" | "starting" | "collecting" | "completed";
};

type MainDashboardScreenProps = {
  telemetry: LightTelemetry;
  vehicleStatus: VehicleStatus;
  diagnosis: DiagnosisRecordSummary | null;
  pendingCount: number;
  manualDiagnosis: ManualDiagnosisViewState;
  requestLoading: boolean;
  onRequestDiagnosis: () => void;
  onOpenHistory: () => void;
};

export const MainDashboardScreen = ({
  telemetry,
  vehicleStatus,
  diagnosis,
  pendingCount,
  manualDiagnosis,
  requestLoading,
  onRequestDiagnosis,
  onOpenHistory,
}: MainDashboardScreenProps) => {
  const hasPending = pendingCount > 0;
  const manualDiagnosisActive =
    manualDiagnosis.status === "starting" ||
    manualDiagnosis.status === "collecting";

  return (
    <div className="grid h-full gap-5 xl:grid-cols-[1.2fr_0.8fr]">
      <DrivingCluster telemetry={telemetry} status={vehicleStatus} />
      <GlassPanel className="flex h-full flex-col justify-between">
        <div className="space-y-5">
          {manualDiagnosisActive ? (
            <>
              <div>
                <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
                  Manual Diagnosis
                </p>
                <h2 className="mt-3 font-display text-3xl text-zinc-50">
                  수동 진단 요청 진행 중
                </h2>
              </div>
              <p className="text-sm leading-7 text-zinc-300">
                최근 ECU 데이터를 수집하고 AI 진단을 진행하고 있습니다.
                <br />
                결과가 준비되면 현재 화면에서 바로 안내합니다.
              </p>
              <div className="rounded-[24px] border border-amber-100/10 bg-amber-100/[0.06] p-5">
                <div className="flex items-center gap-3">
                  <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-amber-100/10">
                    <FileClock size={18} className="text-amber-100" />
                  </div>
                  <div>
                    <p className="text-sm text-zinc-100">
                      {manualDiagnosis.status === "starting"
                        ? "진단 요청을 전송하고 있습니다."
                        : "수동 진단 결과를 기다리는 중입니다."}
                    </p>
                    <p className="mt-1 text-xs text-zinc-500">
                      예상 소요 시간은 약 10초입니다. 진행 중에는 중복 요청이 제한됩니다.
                    </p>
                  </div>
                </div>
              </div>
            </>
          ) : (
            <>
              <div>
                <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
                  Vehicle Overview
                </p>
                <h2 className="mt-3 font-display text-3xl text-zinc-50">
                  {hasPending ? "차량 상태 확인 필요" : "차량 상태 정상"}
                </h2>
              </div>
              <p className="text-sm leading-7 text-zinc-300">
                {hasPending
                  ? "최근 진단 이력 중 아직 확인하지 않은 WATCH 알림이 남아 있습니다."
                  : "최근 주행 데이터에서는 특이 이상이 감지되지 않았습니다."}
              </p>
              <div className="rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
                <div className="flex items-center gap-3">
                  <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-white/6">
                    <FileClock size={18} className="text-amber-100" />
                  </div>
                  <div>
                    <p className="text-sm text-zinc-100">
<<<<<<< HEAD
                      {hasPending
                        ? `미점검 이력 ${pendingCount}건`
                        : "미점검 이력 없음"}
=======
                      {hasPending ? `미점검 이력 ${pendingCount}건` : "미점검 이력 없음"}
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
                    </p>
                    <p className="mt-1 text-xs text-zinc-500">
                      {hasPending && diagnosis
                        ? `${diagnosis.title} 관련 후속 확인이 필요합니다.`
                        : "모든 WATCH 진단 이력을 확인했습니다."}
                    </p>
                  </div>
                </div>
              </div>
            </>
          )}
        </div>
        <div className="grid grid-cols-2 gap-3">
          <ActionButton
            variant="secondary"
            disabled={manualDiagnosisActive}
            loading={requestLoading}
            onClick={onRequestDiagnosis}
          >
            <span className="inline-flex items-center gap-2">
              <SearchCheck size={16} />
              진단 요청
            </span>
          </ActionButton>
          <ActionButton variant="ghost" onClick={onOpenHistory}>
            전체 내역
          </ActionButton>
        </div>
      </GlassPanel>
    </div>
  );
};
