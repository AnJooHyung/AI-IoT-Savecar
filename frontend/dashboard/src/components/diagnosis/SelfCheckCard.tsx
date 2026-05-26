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
  <GlassPanel className="flex h-full min-h-0 flex-col justify-between gap-6 overflow-hidden">
    <div className="flex-1 min-h-0 space-y-6 overflow-y-auto pr-1">
      <div className="space-y-3">
        <p className="text-xs uppercase tracking-[0.28em] text-zinc-500">
          AI Self Check
        </p>
        <ProgressBar value={currentIndex + 1} max={total} />
      </div>
      <div>
        <h3 className="font-display text-2xl leading-snug text-zinc-50 xl:text-3xl">
          {question.question}
        </h3>
      </div>
    </div>

    <div className="grid shrink-0 grid-cols-3 gap-3">
      <ActionButton variant="secondary" onClick={() => onAnswer("YES")}>
        예
      </ActionButton>
      <ActionButton variant="secondary" onClick={() => onAnswer("NO")}>
        아니요
      </ActionButton>
      <ActionButton variant="ghost" onClick={() => onAnswer("UNKNOWN")}>
        모름
      </ActionButton>
    </div>
  </GlassPanel>
);
