import { CheckCircle2 } from "lucide-react";
import type { DiagnosisRecordDetail } from "../../types/diagnosis";
import { formatSeverityLabel } from "../../utils/diagnosisDisplay";
import { ActionButton } from "../common/ActionButton";
import { GlassPanel } from "../layout/GlassPanel";

type CheckCompleteScreenProps = {
  diagnosis: DiagnosisRecordDetail;
  onShowResult: () => void;
};

export const CheckCompleteScreen = ({
  diagnosis,
  onShowResult,
}: CheckCompleteScreenProps) => {
  const primaryCause = diagnosis.causes[0];

  return (
    <div className="flex h-full items-center justify-center">
      <GlassPanel className="flex w-[42rem] flex-col items-center gap-8 border-amber-100/12 bg-amber-100/[0.06] px-10 py-12 text-center">
        <div className="flex h-16 w-16 items-center justify-center rounded-full bg-amber-100/12 text-amber-100">
          <CheckCircle2 size={28} />
        </div>
        <div className="space-y-4">
          <p className="text-xs uppercase tracking-[0.32em] text-amber-100/70">
            Check Complete
          </p>
          <h2 className="font-display text-4xl text-zinc-50">
            상세 진단 완료
          </h2>
          <p className="text-sm leading-7 text-zinc-300">
            사용자 응답과 현재 점수 변화를 모두 반영했습니다.
          </p>
          <p className="text-2xl text-amber-100">
            {diagnosis.title} | AI 예측 심각도{" "}
            {formatSeverityLabel(
              primaryCause?.severityScore ?? diagnosis.anomalyProbability,
            )}
          </p>
        </div>
        <ActionButton onClick={onShowResult}>분석 결과 보기</ActionButton>
      </GlassPanel>
    </div>
  );
};
