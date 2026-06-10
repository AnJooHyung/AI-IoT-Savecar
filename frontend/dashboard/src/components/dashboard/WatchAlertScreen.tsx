import { AlertTriangle } from "lucide-react";
import type { DiagnosisRecordDetail } from "../../types/diagnosis";
import type { LightTelemetry, VehicleStatus } from "../../types/telemetry";
import {
  formatSeverityLabel,
  normalizeDiagnosisLabel,
} from "../../utils/diagnosisDisplay";
import { ActionButton } from "../common/ActionButton";
import { DrivingCluster } from "../cluster/DrivingCluster";
import { GlassPanel } from "../layout/GlassPanel";

type WatchAlertScreenProps = {
  telemetry: LightTelemetry;
  status: VehicleStatus;
  diagnosis: DiagnosisRecordDetail;
  onDismiss: () => void;
  onProceed: (diagnosisId: string) => void;
};

export const WatchAlertScreen = ({
  telemetry,
  status,
  diagnosis,
  onDismiss,
  onProceed,
}: WatchAlertScreenProps) => {
  const canStartSelfCheck = telemetry.gear === "P";
  const primaryCause = diagnosis.causes[0];
  const severityLabel = formatSeverityLabel(
    primaryCause?.severityScore ?? diagnosis.anomalyProbability,
  );

  return (
    <div className="grid h-full gap-5 xl:grid-cols-[1.2fr_0.8fr]">
      <DrivingCluster telemetry={telemetry} status={status} />
      <GlassPanel className="flex h-full flex-col justify-between border-amber-100/15 bg-amber-100/[0.07]">
        <div className="space-y-5">
          <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-amber-100/10 text-amber-100">
            <AlertTriangle size={22} />
          </div>
          <div>
            <p className="text-xs uppercase tracking-[0.32em] text-amber-100/70">
              Watch Detection
            </p>
            <h2 className="mt-3 font-display text-3xl text-amber-50">
              WATCH 이상 감지
            </h2>
          </div>
          <div className="space-y-4 rounded-[24px] border border-amber-100/10 bg-black/10 p-5">
            <p className="text-2xl text-amber-100">
              {normalizeDiagnosisLabel(diagnosis.title)} | AI 예측 심각도{" "}
              {severityLabel}
            </p>
            <p className="text-sm leading-7 text-zinc-200">
              {diagnosis.message}
            </p>
            {primaryCause ? (
              <div className="grid grid-cols-2 gap-3 text-sm">
                <div className="rounded-2xl border border-white/8 bg-white/[0.03] p-3">
                  <p className="text-zinc-400">AI 예측 점수</p>
                  <p className="mt-2 text-amber-100">
                    {Math.round(primaryCause.priorityScore ?? primaryCause.score)}
                  </p>
                </div>
                <div className="rounded-2xl border border-white/8 bg-white/[0.03] p-3">
                  <p className="text-zinc-400">AI 예측 심각도</p>
                  <p className="mt-2 text-amber-100">{severityLabel}</p>
                </div>
              </div>
            ) : null}
          </div>
        </div>
        <div className="space-y-3">
          <p className="text-sm text-amber-50/85">
            {canStartSelfCheck
              ? "P 상태에서 상세 진단을 시작할 수 있습니다."
              : "안전을 위해 P 기어 상태에서만 상세 진단이 가능합니다."}
          </p>
          <div className="grid grid-cols-2 gap-3">
            <ActionButton variant="ghost" onClick={onDismiss}>
              나중에
            </ActionButton>
            <ActionButton
              disabled={!canStartSelfCheck}
              onClick={() => {
                if (canStartSelfCheck) {
                  onProceed(diagnosis.diagnosisId);
                }
              }}
            >
              상세 진단
            </ActionButton>
          </div>
        </div>
      </GlassPanel>
    </div>
  );
};
