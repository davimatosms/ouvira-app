import { cx } from "@/components/ui/primitives";

const BASE = "inline-flex items-center justify-center gap-2 rounded-md font-medium transition-colors duration-150 disabled:cursor-not-allowed disabled:opacity-50";
const VARIANTS = {
  primary: "bg-azul text-white hover:bg-azul-2 active:bg-azul-3",
  secondary: "border border-track bg-white text-ink hover:bg-sand",
  ghost: "text-ink-2 hover:bg-sand",
  danger: "bg-err text-white hover:bg-err-dark",
  dangerOutline: "border border-err bg-white text-err hover:bg-err-soft",
} as const;
const SIZES = { sm: "h-7 px-3 text-[13px]", md: "h-8 px-3.5 text-[13px]", lg: "h-9 px-4 text-[14px]" } as const;

export function buttonClass(variant: keyof typeof VARIANTS = "primary", size: keyof typeof SIZES = "md", extra?: string) {
  return cx(BASE, VARIANTS[variant], SIZES[size], extra);
}
