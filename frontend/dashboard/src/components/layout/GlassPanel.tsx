import type { ReactNode } from "react";

type GlassPanelProps = {
  children: ReactNode;
  className?: string;
};

export const GlassPanel = ({ children, className = "" }: GlassPanelProps) => (
  <section
    className={`rounded-[28px] border border-white/10 bg-white/[0.045] p-6 shadow-glass backdrop-blur-2xl ${className}`}
  >
    {children}
  </section>
);
