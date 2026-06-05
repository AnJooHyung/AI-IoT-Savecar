import { ChevronLeft, Clock3, ShieldAlert, ShieldCheck } from "lucide-react";
import type {
  DiagnosisRecordDetail,
  DiagnosisRecordSummary,
  ManualDiagnosisViewModel,
} from "../../types/diagnosis";
import { formatSeverityLabel } from "../../utils/diagnosisDisplay";
import { ActionButton } from "../common/ActionButton";
import { ManualResultGuideScreen } from "./ManualResultGuideScreen";
import { ResultGuideScreen } from "./ResultGuideScreen";

type DiagnosisHistoryScreenProps = {
  history: DiagnosisRecordSummary[];
  selectedDiagnosisId: string | null;
  selectedDiagnosis: DiagnosisRecordDetail | null;
  selectedManualDiagnosis: ManualDiagnosisViewModel | null;
  loading: boolean;
  onBack: () => void;
  onSelectDiagnosis: (item: DiagnosisRecordSummary) => void;
  onReserve: () => void;
};

const formatDetectedAt = (value: string) =>
  new Intl.DateTimeFormat("ko-KR", {
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(value));

export const DiagnosisHistoryScreen = ({
  history,
  selectedDiagnosisId,
  selectedDiagnosis,
  selectedManualDiagnosis,
  loading,
  onBack,
  onSelectDiagnosis,
  onReserve,
}: DiagnosisHistoryScreenProps) => (
  <div className="grid h-full min-h-0 gap-5 xl:grid-cols-[0.82fr_1.18fr]">
    <section className="flex h-full min-h-0 flex-col rounded-[28px] border border-white/10 bg-white/[0.045] p-6 shadow-glass backdrop-blur-2xl">
      <div className="flex items-center justify-between gap-3">
        <div>
          <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
            Diagnosis History
          </p>
          <h2 className="mt-2 font-display text-3xl text-zinc-50">
            전체 진단 내역
          </h2>
        </div>
        <ActionButton variant="ghost" onClick={onBack}>
          <span className="inline-flex items-center gap-2">
            <ChevronLeft size={16} />
            대시보드
          </span>
        </ActionButton>
      </div>

      <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
        {loading ? (
          <div className="flex h-full items-center justify-center rounded-[24px] border border-white/8 bg-white/[0.03] text-sm text-zinc-400">
            진단 이력을 불러오는 중입니다.
          </div>
        ) : history.length === 0 ? (
          <div className="flex h-full items-center justify-center rounded-[24px] border border-dashed border-white/10 bg-white/[0.03] px-6 text-center text-sm leading-7 text-zinc-400">
            아직 저장된 진단 이력이 없습니다.
          </div>
        ) : (
          <div className="space-y-3">
            {history.map((item) => {
              const active = item.diagnosisId === selectedDiagnosisId;
              const reviewed = item.reviewed;
              const primaryCause = item.causes[0];
              const severityScore =
                primaryCause?.severityScore ??
                primaryCause?.score ??
                item.anomalyProbability;

              return (
                <button
                  key={item.diagnosisId}
                  type="button"
                  onClick={() => onSelectDiagnosis(item)}
                  className={`w-full rounded-[24px] border p-4 text-left transition ${
                    active
                      ? "border-amber-100/20 bg-amber-100/[0.09]"
                      : "border-white/8 bg-white/[0.03] hover:bg-white/[0.05]"
                  }`}
                >
                  <div className="flex items-start justify-between gap-4">
                    <div className="space-y-2">
                      <div className="flex items-center gap-2 text-xs tracking-[0.18em] text-zinc-400">
                        <Clock3 size={13} />
                        <span>{formatDetectedAt(item.detectedAt)}</span>
                      </div>
                      <p className="text-base text-zinc-50">{item.title}</p>
                      <p className="text-sm text-zinc-400">{item.message}</p>
                    </div>
                    <div className="space-y-3 text-right">
                      <span className="inline-flex items-center gap-2 whitespace-nowrap rounded-full border border-white/10 px-3 py-1 text-[11px] tracking-[0.18em] text-zinc-200">
                        <span className="inline-flex h-[13px] w-[13px] shrink-0 items-center justify-center">
                          {reviewed ? (
                            <ShieldCheck size={13} className="text-emerald-100" />
                          ) : (
                            <ShieldAlert size={13} className="text-amber-100" />
                          )}
                        </span>
                        {reviewed ? "확인 완료" : "미확인"}
                      </span>
                      {item.triggerType === "AUTO" && item.status === "WATCH" ? (
                        <p className="text-sm text-amber-100">
                          AI 예측 심각도 {formatSeverityLabel(severityScore)}
                        </p>
                      ) : null}
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </section>

    <div className="min-h-0">
      {selectedManualDiagnosis ? (
        <ManualResultGuideScreen
          result={selectedManualDiagnosis}
          primaryActionLabel="대시보드로"
          onPrimaryAction={onBack}
          secondaryActionLabel="정비 예약"
          onSecondaryAction={onReserve}
        />
      ) : selectedDiagnosis ? (
        <ResultGuideScreen
          diagnosis={selectedDiagnosis}
          primaryActionLabel="대시보드로"
          onPrimaryAction={onBack}
          secondaryActionLabel="정비 예약"
          onSecondaryAction={onReserve}
        />
      ) : (
        <div className="flex h-full items-center justify-center rounded-[28px] border border-dashed border-white/10 bg-white/[0.03] px-8 text-center text-sm leading-7 text-zinc-400">
          목록에서 진단 이력을 선택하면 상세 결과를 확인할 수 있습니다.
        </div>
      )}
    </div>
  </div>
);
