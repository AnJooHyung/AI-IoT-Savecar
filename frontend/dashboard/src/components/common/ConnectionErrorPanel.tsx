import { AlertTriangle, RefreshCw } from "lucide-react";
import { ActionButton } from "./ActionButton";

type ConnectionErrorPanelProps = {
  title: string;
  message: string;
  onRetry: () => void;
};

export const ConnectionErrorPanel = ({
  title,
  message,
  onRetry,
}: ConnectionErrorPanelProps) => (
  <div className="absolute inset-0 z-40 flex items-center justify-center bg-black/55 px-6 backdrop-blur-md">
    <div className="w-[min(520px,100%)] rounded-[32px] border border-amber-100/15 bg-[#0b0d11]/95 p-8 shadow-[0_28px_90px_rgba(0,0,0,0.5)]">
      <div className="flex items-start gap-4">
        <div className="mt-1 flex h-12 w-12 items-center justify-center rounded-2xl bg-amber-100/10 text-amber-100">
          <AlertTriangle size={22} />
        </div>
        <div className="min-w-0 flex-1">
          <p className="text-xs uppercase tracking-[0.3em] text-amber-100/70">
            Connection Error
          </p>
          <h2 className="mt-2 font-display text-2xl text-zinc-50">{title}</h2>
          <p className="mt-3 text-sm leading-7 text-zinc-300">{message}</p>
          <div className="mt-6">
            <ActionButton onClick={onRetry}>
              <span className="inline-flex items-center gap-2">
                <RefreshCw size={16} />
                다시 연결
              </span>
            </ActionButton>
          </div>
        </div>
      </div>
    </div>
  </div>
);
