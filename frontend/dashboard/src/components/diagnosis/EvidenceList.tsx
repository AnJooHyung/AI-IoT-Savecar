import type { EvidenceItem } from "../../types/diagnosis";

type EvidenceListProps = {
  evidence: EvidenceItem[];
};

export const EvidenceList = ({ evidence }: EvidenceListProps) => (
  <div className="space-y-3">
    {evidence.map((item) => (
      <div key={item.id} className="rounded-[22px] border border-white/8 bg-white/[0.03] p-4">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-sm text-zinc-100">{item.label}</p>
            <p className="mt-2 text-xs leading-5 text-zinc-400">{item.reason}</p>
          </div>
          <div className="text-right">
            <p className="text-sm text-amber-100">{item.value}</p>
            {item.normalRange ? <p className="mt-1 text-xs text-zinc-500">{item.normalRange}</p> : null}
          </div>
        </div>
      </div>
    ))}
  </div>
);
