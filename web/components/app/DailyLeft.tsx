"use client";

import { cx } from "@/components/ui/primitives";
import { plural } from "@/lib/format";
import { DAILY_LOW_MIN, saldoQueVale } from "@/lib/usage";
import { useApp } from "./AppProvider";

/** Linha curta "Restam X min hoje" nas janelas de envio e de gravação (#455). Some sem os dados da API. */
export function DailyLeft({ className }: { className?: string }) {
  const { me } = useApp();
  const saldo = saldoQueVale(me);
  if (!saldo) return null;
  const { minutos, periodo } = saldo;
  const low = minutos < DAILY_LOW_MIN;
  const quando = periodo === "dia" ? "hoje" : "neste mês";
  const text = minutos === 0
    ? periodo === "dia" ? "Você já usou os minutos de hoje. Amanhã o limite do dia recomeça." : "Você já usou os minutos deste mês. O limite recomeça no mês que vem."
    : `Restam ${plural(minutos, "minuto", "minutos")} ${quando}.${low ? " Um arquivo mais longo que isso será recusado." : ""}`;
  return <p className={cx("text-[12px]", low ? "font-medium text-err" : "text-mute", className)}>{text}</p>;
}
