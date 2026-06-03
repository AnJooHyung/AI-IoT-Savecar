import { LoaderCircle } from "lucide-react";
import type { ButtonHTMLAttributes, ReactNode } from "react";

type ActionButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  children: ReactNode;
  variant?: "primary" | "secondary" | "ghost";
  fullWidth?: boolean;
  loading?: boolean;
};

const variantStyles = {
  primary:
    "bg-gradient-to-r from-amber-200/90 via-amber-300/80 to-amber-100/90 text-zinc-950 shadow-[0_12px_32px_rgba(215,168,94,0.28)]",
  secondary: "bg-white/8 text-white border border-white/10 hover:bg-white/12",
  ghost: "bg-transparent text-zinc-300 border border-white/8 hover:bg-white/6",
};

export const ActionButton = ({
  children,
  className = "",
  disabled,
  fullWidth,
  loading = false,
  variant = "primary",
  ...props
}: ActionButtonProps) => (
  <button
    disabled={disabled || loading}
    className={`rounded-2xl px-5 py-3 text-sm font-medium tracking-[0.02em] transition ${variantStyles[variant]} ${
      fullWidth ? "w-full" : ""
    } ${
      disabled || loading
        ? "cursor-not-allowed opacity-45 hover:bg-inherit active:scale-100"
        : "active:scale-[0.98]"
    } ${className}`}
    {...props}
  >
    <span className="inline-flex items-center justify-center gap-2">
      {loading ? <LoaderCircle size={16} className="animate-spin" /> : null}
      {children}
    </span>
  </button>
);
