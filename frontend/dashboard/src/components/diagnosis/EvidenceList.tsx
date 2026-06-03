import type { EvidenceItem } from "../../types/diagnosis";

type EvidenceListProps = {
  evidence: EvidenceItem[];
  fallbackMessage?: string;
};

const toEvidenceValue = (value: string) =>
  /^\d+$/.test(value) ? `${value}위` : value;

export const EvidenceList = ({
  evidence,
  fallbackMessage = "센서 이상 징후 정보를 아직 받지 못했습니다. 상세 진단 데이터가 적용되면 다시 확인해 주세요.",
}: EvidenceListProps) => {
  if (evidence.length === 0) {
    return (
      <div className="rounded-[22px] border border-dashed border-white/10 bg-white/[0.03] p-5">
        <p className="text-sm leading-7 text-zinc-300">{fallbackMessage}</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      {evidence.map((item) => (
        <div
          key={item.id}
          className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4"
        >
          <div className="flex items-start justify-between gap-4">
            <div>
              <p className="text-sm text-zinc-100">{item.label}</p>
              {item.reason ? (
                <p className="mt-2 text-xs leading-5 text-zinc-400">
                  {item.reason}
                </p>
              ) : null}
            </div>
            <div className="text-right">
              <p className="text-sm text-amber-100">
                {toEvidenceValue(item.value)}
              </p>
              {item.normalRange ? (
                <p className="mt-1 text-xs text-zinc-500">{item.normalRange}</p>
              ) : null}
            </div>
          </div>
        </div>
      ))}
    </div>
  );
};
