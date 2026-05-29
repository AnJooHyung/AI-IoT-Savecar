import { LoaderCircle } from "lucide-react";

type LoadingOverlayProps = {
  message: string;
};

export const LoadingOverlay = ({ message }: LoadingOverlayProps) => (
  <div className="absolute inset-0 z-30 flex items-center justify-center bg-black/45 backdrop-blur-md">
    <div className="w-[min(420px,calc(100%-2rem))] rounded-[28px] border border-white/10 bg-[#0b0d11]/95 px-7 py-6 shadow-[0_24px_80px_rgba(0,0,0,0.45)]">
      <div className="flex items-center gap-4">
        <div className="flex h-12 w-12 items-center justify-center rounded-2xl border border-amber-100/10 bg-amber-100/10">
          <LoaderCircle size={22} className="animate-spin text-amber-100" />
        </div>
        <div>
          <p className="text-xs uppercase tracking-[0.3em] text-zinc-500">Loading</p>
          <p className="mt-2 text-base text-zinc-100">{message}</p>
        </div>
      </div>
    </div>
  </div>
);
