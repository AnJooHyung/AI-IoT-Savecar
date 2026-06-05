import type { ManualDiagnosisViewModel } from "../../types/diagnosis";
import { ActionButton } from "../common/ActionButton";
import { GlassPanel } from "../layout/GlassPanel";

type ManualResultGuideScreenProps = {
  result: ManualDiagnosisViewModel;
  primaryActionLabel?: string;
  onPrimaryAction?: () => void;
  secondaryActionLabel?: string;
  onSecondaryAction?: () => void;
};

const renderBulletList = (items: string[]) => (
  <ul className="mt-3 space-y-2 text-sm leading-6 text-zinc-300">
    {items.map((item, index) => (
      <li key={`${item}-${index}`} className="flex gap-2">
        <span className="mt-[0.45rem] h-1.5 w-1.5 shrink-0 rounded-full bg-amber-100" />
        <span>{item}</span>
      </li>
    ))}
  </ul>
);

export const ManualResultGuideScreen = ({
  result,
  primaryActionLabel,
  onPrimaryAction,
  secondaryActionLabel,
  onSecondaryAction,
}: ManualResultGuideScreenProps) => {
  const topCauses = result.rankedCauses.slice(0, 3);
  const topCheckItems = topCauses.flatMap((cause) => cause.checkItems ?? []);

  return (
    <div className="flex h-full min-h-0 flex-col gap-5">
      <div className="rounded-[24px] border border-amber-100/10 bg-amber-100/[0.07] px-6 py-4">
        <p className="text-sm tracking-[0.12em] text-amber-100">
          수동진단 | 수동진단 결과 | 입력한 증상을 기반으로 가능한 원인을
          정리했습니다.
        </p>
      </div>

      <div className="grid min-h-0 flex-1 gap-5 xl:grid-cols-[1.1fr_0.9fr]">
        <GlassPanel className="flex h-full min-h-0 flex-col overflow-hidden">
          <div className="flex min-h-0 flex-1 flex-col">
            <div className="shrink-0">
              <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">
                증상 기반 진단
              </p>
              <h3 className="mt-3 font-display text-3xl text-amber-100">
                수동진단 결과
              </h3>
              <p className="mt-4 text-sm leading-7 text-zinc-200">
                {result.summary}
              </p>
            </div>

            <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
              <div className="grid gap-4">
                <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
                  <p className="text-sm text-zinc-100">권장 조치</p>
                  {result.actionGuide.length > 0 ? (
                    renderBulletList(result.actionGuide)
                  ) : (
                    <p className="mt-2 text-sm leading-6 text-zinc-300">
                      추가 권장 조치를 준비 중입니다.
                    </p>
                  )}
                </div>

                <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
                  <p className="text-sm text-zinc-100">우선 점검 항목</p>
                  {topCheckItems.length > 0 ? (
                    renderBulletList(topCheckItems)
                  ) : (
                    <p className="mt-2 text-sm leading-6 text-zinc-300">
                      우선순위가 높은 원인 후보를 기준으로 점검 항목을 확인해
                      주세요.
                    </p>
                  )}
                </div>

                <div className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
                  <p className="text-sm text-zinc-100">주의 사항</p>
                  <p className="mt-2 text-sm leading-6 text-zinc-300">
                    {result.disclaimer}
                  </p>
                </div>
              </div>
            </div>
          </div>

          {primaryActionLabel || secondaryActionLabel ? (
            <div
              className={`mt-6 shrink-0 grid gap-3 ${
                primaryActionLabel && secondaryActionLabel
                  ? "grid-cols-2"
                  : "grid-cols-1"
              }`}
            >
              {primaryActionLabel ? (
                <ActionButton
                  variant={secondaryActionLabel ? "secondary" : "primary"}
                  onClick={onPrimaryAction}
                >
                  {primaryActionLabel}
                </ActionButton>
              ) : null}
              {secondaryActionLabel ? (
                <ActionButton onClick={onSecondaryAction}>
                  {secondaryActionLabel}
                </ActionButton>
              ) : null}
            </div>
          ) : null}
        </GlassPanel>

        <GlassPanel className="flex h-full min-h-0 flex-col overflow-hidden">
          <div className="shrink-0 space-y-2">
            <p className="text-xs uppercase tracking-[0.32em] text-zinc-500">
              입력 근거
            </p>
            <h3 className="font-display text-2xl text-zinc-50">
              입력한 증상과 가능한 원인
            </h3>
          </div>

          <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
            <div className="grid gap-4">
              <div className="rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
                <p className="text-sm text-zinc-100">입력한 증상</p>
                <p className="mt-3 text-sm leading-7 text-zinc-300">
                  {result.userSymptom}
                </p>
              </div>

              <div className="rounded-[24px] border border-white/8 bg-white/[0.03] p-5">
                <p className="text-sm text-zinc-100">가능한 원인 순위</p>
                <div className="mt-4 space-y-4">
                  {topCauses.map((cause, index) => (
                    <div
                      key={`${cause.id}-${index}`}
                      className="rounded-[18px] border border-white/8 bg-black/10 p-4"
                    >
                      <p className="text-base text-amber-100">
                        {(cause.rank ?? index + 1) + "순위 | " + cause.name}
                      </p>
                      <p className="mt-2 text-sm leading-6 text-zinc-300">
                        {cause.reason ??
                          "현재 입력한 증상을 기준으로 가능한 원인 후보입니다."}
                      </p>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        </GlassPanel>
      </div>
    </div>
  );
};
