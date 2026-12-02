import { cx } from "@/components/ui/primitives";

const BASE = "inline-flex items-center justify-center gap-2 rounded-full font-bold transition-[transform,box-shadow,background-color,opacity] duration-300 disabled:cursor-not-allowed disabled:opacity-50";
const VARIANTS = {
  primary: "bg-azul text-white shadow-[0_8px_20px_rgba(36,89,232,0.24)] hover:-translate-y-px hover:bg-azul-2 active:bg-azul-3 active:scale-[0.985]",
  secondary: "border border-line bg-white text-ink hover:bg-sand",
  ghost: "text-ink-2 hover:bg-sand",
  danger: "bg-err text-white hover:bg-err-dark",
  dangerOutline: "border border-err-line bg-white text-err hover:bg-[#FEF2F2]",
} as const;
const SIZES = { sm: "h-9 px-4 text-[14px]", md: "h-11 px-6 text-[15px]", lg: "h-[52px] px-8 text-[16px]" } as const;

export function buttonClass(variant: keyof typeof VARIANTS = "primary", size: keyof typeof SIZES = "md", extra?: string) {
  return cx(BASE, VARIANTS[variant], SIZES[size], extra);
}

