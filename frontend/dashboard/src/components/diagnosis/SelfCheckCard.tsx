import type { ChecklistAnswer, ChecklistQuestion } from "../../types/diagnosis";
import { ActionButton } from "../common/ActionButton";
import { ProgressBar } from "../common/ProgressBar";
import { GlassPanel } from "../layout/GlassPanel";

type SelfCheckCardProps = {
  question: ChecklistQuestion;
  currentIndex: number;
  total: number;
  onAnswer: (answer: ChecklistAnswer) => void;
};

export const SelfCheckCard = ({
  question,
  currentIndex,
  total,
  onAnswer,
}: SelfCheckCardProps) => (
  <GlassPanel className="flex h-full flex-col justify-between gap-8">
    <div className="space-y-8">
      <div className="space-y-3">
        <p className="text-xs uppercase tracking-[0.28em] text-zinc-500">AI Self Check</p>
        <ProgressBar value={currentIndex + 1} max={total} />
      </div>
      <div>
        <h3 className="font-display text-3xl leading-snug text-zinc-50">{question.question}</h3>
      </div>
    </div>

    <div className="grid grid-cols-3 gap-3">
      <ActionButton variant="secondary" onClick={() => onAnswer("YES")}>
        예
      </ActionButton>
      <ActionButton variant="secondary" onClick={() => onAnswer("NO")}>
        아니오
      </ActionButton>
      <ActionButton variant="ghost" onClick={() => onAnswer("UNKNOWN")}>
        모름
      </ActionButton>
    </div>
  </GlassPanel>
);
