import { CheckCircle2 } from "lucide-react";
import type { DiagnosisRecordDetail } from "../../types/diagnosis";
import { ActionButton } from "../common/ActionButton";
import { GlassPanel } from "../layout/GlassPanel";

type CheckCompleteScreenProps = {
  diagnosis: DiagnosisRecordDetail;
  onShowResult: () => void;
};

export const CheckCompleteScreen = ({
  diagnosis,
  onShowResult,
}: CheckCompleteScreenProps) => (
  <div className="flex h-full items-center justify-center">
    <GlassPanel className="flex w-[42rem] flex-col items-center gap-8 border-amber-100/12 bg-amber-100/[0.06] px-10 py-12 text-center">
      <div className="flex h-16 w-16 items-center justify-center rounded-full bg-amber-100/12 text-amber-100">
        <CheckCircle2 size={28} />
      </div>
      <div className="space-y-4">
        <p className="text-xs uppercase tracking-[0.32em] text-amber-100/70">
          Check Complete
        </p>
        <h2 className="font-display text-4xl text-zinc-50">자가 점검 완료</h2>
        <p className="text-sm leading-7 text-zinc-300">
          사용자 응답과 센서 근거를 함께 분석했습니다.
        </p>
        <p className="text-2xl text-amber-100">
          {diagnosis.title} 이상 가능성 {diagnosis.anomalyProbability}%
        </p>
      </div>
      <ActionButton onClick={onShowResult}>분석 결과 보기</ActionButton>
    </GlassPanel>
  </div>
);
