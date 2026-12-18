"use client";

import { cx } from "@/components/ui/primitives";
import { plural } from "@/lib/format";
import { DAILY_LOW_MIN, dailyLeft } from "@/lib/usage";
import { useApp } from "./AppProvider";

/** Linha curta "Restam X min hoje" nas janelas de envio e de gravação (#455). Some sem os dados da API. */
export function DailyLeft({ className }: { className?: string }) {
  const { me } = useApp();
  const left = dailyLeft(me);
  if (left === null) return null;
  const low = left < DAILY_LOW_MIN;
  const text = left === 0
    ? "Você já usou os minutos de hoje. Amanhã o limite do dia recomeça."
    : `Restam ${plural(left, "minuto", "minutos")} hoje.${low ? " Um arquivo mais longo que isso será recusado." : ""}`;
  return <p className={cx("text-[12px]", low ? "font-medium text-err" : "text-mute", className)}>{text}</p>;
}
