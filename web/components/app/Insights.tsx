"use client";

import { api } from "@/lib/api";
import { cx } from "@/components/ui/primitives";
import type { MeetingInsights, Mood, SpeakerEngagement } from "@/lib/types";
import { useLoad } from "@/lib/useLoad";

/** Sentimento e engajamento são estimativas só pela fala; sem o dado (reunião antiga, erro) a tela segue sem eles. */
export function useInsights(meetingId: string) {
  const { data } = useLoad<MeetingInsights | null>(() => api.getInsights(meetingId).catch(() => null), `insights|${meetingId}`);
  return data ?? null;
}

const MOOD = {
  positivo: { text: "Positivo", cls: "bg-ok-soft text-ok" },
  neutro: { text: "Neutro", cls: "bg-neutral-soft text-ink-2" },
  negativo: { text: "Negativo", cls: "bg-err-soft text-err-dark" },
} as const;

const signed = (n: number) => `${n > 0 ? "+" : ""}${n.toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 })}`;

export function MoodChip({ mood, prefix, className }: { mood: Mood; prefix?: string; className?: string }) {
  const m = MOOD[mood.label] ?? MOOD.neutro;
  return (
    <span title={mood.reason ?? undefined} className={cx("inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold", m.cls, className)}>
      {prefix ? `${prefix} ` : ""}{m.text} <span className="font-medium tabular-nums opacity-80">{signed(mood.score)}</span>
    </span>
  );
}

const LEVEL = {
  alto: "bg-ok-soft text-ok",
  médio: "bg-warn-soft text-warn",
  baixo: "bg-err-soft text-err-dark",
} as const;

export function EngagementChip({ score, level, prefix, className }: { score: number; level: keyof typeof LEVEL; prefix?: string; className?: string }) {
  return (
    <span className={cx("inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold", LEVEL[level], className)}>
      {prefix ? `${prefix} ` : ""}Engajamento {level} <span className="font-medium tabular-nums opacity-80">{score}</span>
    </span>
  );
}

export const levelOf = (score: number): keyof typeof LEVEL => (score >= 70 ? "alto" : score >= 40 ? "médio" : "baixo");

/** Selos da reunião inteira (clima e engajamento) com o aviso de que é estimativa. */
export function MeetingMoodBar({ data }: { data: MeetingInsights }) {
  return (
    <div className="rounded-md border border-line bg-bg px-3.5 py-3">
      <div className="flex flex-wrap items-center gap-2">
        <span className="text-[12px] font-semibold text-ink-2">A reunião no geral</span>
        {data.tone && <MoodChip mood={data.tone} prefix="Clima" />}
        <EngagementChip score={data.engagement.score} level={data.engagement.level} />
      </div>
      {data.tone?.reason && <p className="mt-1.5 text-[12px] leading-[1.5] text-ink-2">{data.tone.reason}</p>}
      {data.engagement.reasons.length > 0 && <p className="mt-1 text-[12px] leading-[1.5] text-mute">{data.engagement.reasons.join(" · ")}.</p>}
      {data.topics.length > 0 && (
        <p className="mt-2 flex flex-wrap items-center gap-1.5 text-[12px] text-mute">
          Por assunto:
          {data.topics.map((t) => <MoodChip key={t.title} mood={{ label: t.label, score: t.score, reason: null }} prefix={t.title} />)}
        </p>
      )}
      <p className="mt-2 text-[11px] text-mute">{data.note}</p>
    </div>
  );
}

/** Detalhe do engajamento de uma pessoa (nota, perguntas, turnos e motivos). */
export function EngagementDetail({ e }: { e: SpeakerEngagement }) {
  return (
    <p className="mt-1.5 text-[12px] leading-[1.5] text-ink-2">
      <span className="font-semibold">Nota {e.score}/100.</span> {e.reasons.join(" · ")}.
      <span className="text-mute"> {e.turns} turnos{e.avgResponseSec !== null ? "" : ", sem respostas a outros falantes"}.</span>
    </p>
  );
}
