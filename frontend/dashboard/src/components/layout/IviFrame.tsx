import type { ReactNode } from "react";

type IviFrameProps = {
  children: ReactNode;
};

export const IviFrame = ({ children }: IviFrameProps) => (
  <div className="mx-auto flex w-[min(1440px,96vw)] flex-col gap-5 rounded-[36px] border border-white/10 bg-ivi-grid p-4 shadow-[0_30px_120px_rgba(0,0,0,0.42)] xl:p-5">
    <div className="aspect-[8/3] min-h-[680px] overflow-hidden rounded-[34px] border border-white/8 bg-[linear-gradient(180deg,rgba(255,255,255,0.05),rgba(255,255,255,0.015))] p-4 xl:p-5">
      <div className="flex h-full flex-col gap-5">{children}</div>
    </div>
  </div>
);
