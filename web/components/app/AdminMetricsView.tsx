"use client";

import { useState } from "react";
import { ApiError, api } from "@/lib/api";
import { useLoad } from "@/lib/useLoad";
import type { AdminMetrics } from "@/lib/types";
import { AdminFeedbackView } from "./AdminFeedbackView";
import { AdminInvitesView } from "./AdminInvitesView";
import { AdminWaitlistView } from "./AdminWaitlistView";
import { Card, Notice, PageHeader, Select, Skeleton } from "./ui";

type Loaded = { forbidden: true } | { forbidden: false; m: AdminMetrics };

const PERIODS = [
  { id: 7, label: "7 dias" },
  { id: 30, label: "30 dias" },
  { id: 90, label: "90 dias" },
];

const nf = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });
const num = (n: number | null | undefined) => (n == null ? "—" : nf.format(n));
const pct = (r: number | null) => (r == null ? "—" : `${nf.format(r * 100)}%`);
function dur(s: number | null) {
  if (s == null) return "—";
  if (s < 90) return `${Math.round(s)} s`;
  return `${nf.format(s / 60)} min`;
}

const brasilia = new Intl.DateTimeFormat("pt-BR", {
  timeZone: "America/Sao_Paulo",
  day: "2-digit",
  month: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
});

/** O número grande é só quem é de fora da equipe; o total conta os cadastros de teste dos admins. */
function waitlistSub(w: AdminMetrics["waitlist"]) {
  const total = `${num(w.total)} com a equipe`;
  if (!w.lastExternalAt) return `${total}, nenhum de fora ainda`;
  return `${total}. Último de fora: ${brasilia.format(new Date(w.lastExternalAt))} (Brasília)`;
}

function Tile({ label, value, sub }: { label: string; value: string; sub?: string }) {
  return (
    <Card className="px-4 py-3.5">
      <p className="text-[12px] font-semibold uppercase tracking-[0.04em] text-mute">{label}</p>
      <p className="mt-1 font-display text-[28px] font-extrabold leading-none tracking-[-0.015em]">{value}</p>
      {sub && <p className="mt-1.5 text-[12px] text-ink-2">{sub}</p>}
    </Card>
  );
}

/** Barras empilhadas por dia, em SVG: prontas (navy), falhas (erro) e o resto, em andamento ou na fila (céu). */
function DailyChart({ daily }: { daily: AdminMetrics["daily"] }) {
  const W = 640;
  const H = 160;
  const max = Math.max(1, ...daily.map((d) => d.meetingsCreated));
  const slot = W / daily.length;
  const bar = Math.max(2, slot * 0.7);
  const y = (n: number) => (n / max) * H;
  return (
    <div>
      <svg viewBox={`0 0 ${W} ${H + 4}`} role="img" aria-label="Reuniões por dia" className="h-44 w-full">
        <line x1="0" x2={W} y1={H + 0.5} y2={H + 0.5} className="stroke-line" />
        {daily.map((d, i) => {
          const x = i * slot + (slot - bar) / 2;
          const rest = Math.max(0, d.meetingsCreated - d.meetingsDone - d.meetingsFailed);
          const hDone = y(d.meetingsDone);
          const hFail = y(d.meetingsFailed);
          const hRest = y(rest);
          return (
            <g key={d.date}>
              <title>{`${d.date}: ${d.meetingsCreated} criadas, ${d.meetingsDone} prontas, ${d.meetingsFailed} falhas, ${d.newUsers} novos usuários`}</title>
              <rect x={x} width={bar} y={H - hDone} height={hDone} className="fill-navy" />
              <rect x={x} width={bar} y={H - hDone - hFail} height={hFail} className="fill-err" />
              <rect x={x} width={bar} y={H - hDone - hFail - hRest} height={hRest} className="fill-ceu" />
            </g>
          );
        })}
      </svg>
      <div className="mt-1 flex justify-between text-[11px] text-mute">
        <span>{daily[0]?.date}</span>
        <span>{daily[daily.length - 1]?.date}</span>
      </div>
      <ul className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-[12px] text-ink-2">
        <li className="flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-sm bg-navy" />Prontas</li>
        <li className="flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-sm bg-err" />Falhas</li>
        <li className="flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-sm bg-ceu" />Na fila ou em andamento</li>
      </ul>
    </div>
  );
}

function Breakdown({ title, data, empty }: { title: string; data: Record<string, number>; empty: string }) {
  const rows = Object.entries(data).sort((a, b) => b[1] - a[1]);
  return (
    <Card className="px-4 py-3.5">
      <h2 className="text-[14px] font-semibold">{title}</h2>
      {rows.length === 0 ? (
        <p className="mt-2 text-[13px] text-ink-2">{empty}</p>
      ) : (
        <table className="mt-2 w-full text-[13px]">
          <tbody>
            {rows.map(([k, v]) => (
              <tr key={k} className="border-t border-line first:border-t-0">
                <td className="py-1.5 font-mono text-[12px]">{k}</td>
                <td className="py-1.5 text-right font-semibold">{v}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </Card>
  );
}

export function AdminMetricsView() {
  const [days, setDays] = useState(7);
  const { data, loading, error } = useLoad<Loaded>(
    () =>
      api.adminMetrics(days).then(
        (m): Loaded => ({ forbidden: false, m }),
        (e): Loaded => {
          // a API responde 404 para quem não é admin (#160); 403 fica por compatibilidade
          if (e instanceof ApiError && (e.status === 404 || e.status === 403)) return { forbidden: true };
          throw e;
        },
      ),
    `admin-metricas|${days}`,
  );

  if (data?.forbidden) {
    return (
      <>
        <PageHeader title="Métricas" />
        <Notice tone="warn">Você não tem acesso a esta página.</Notice>
      </>
    );
  }
  const m = data && !data.forbidden ? data.m : undefined;

  return (
    <>
      <PageHeader title="Métricas" sub="Como o beta está indo" action={<Select value={days} onChange={setDays} items={PERIODS} label="Período" />} />
      {error && <Notice tone="error" className="mb-4">Não foi possível carregar as métricas. Tente de novo em instantes.</Notice>}
      {!m && loading && <Skeleton className="h-64 w-full" />}
      {m && (
        <div className={loading ? "opacity-60" : undefined}>
          <div className="grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-6">
            <Tile label="Lista de espera" value={num(m.waitlist.external)} sub={waitlistSub(m.waitlist)} />
            <Tile label="Usuários" value={num(m.users.total)} sub={`${m.users.newInWindow} novos, ${m.users.activeInWindow} ativos`} />
            <Tile label="Reuniões" value={num(m.meetings.created)} sub={`${num(m.usage.audioMinutes)} min de áudio prontos`} />
            <Tile label="Sucesso" value={pct(m.meetings.successRate)} sub="prontas entre as terminadas" />
            <Tile label="Tempo p95" value={dur(m.processing.p95Seconds)} sub={`mediana ${dur(m.processing.p50Seconds)}, média ${dur(m.processing.avgSeconds)}`} />
            <Tile label="Fila" value={String(m.processing.queuedJobs)} sub={m.processing.oldestQueuedSeconds == null ? "vazia" : `a mais antiga espera ${dur(m.processing.oldestQueuedSeconds)}`} />
          </div>

          <Card className="mt-4 px-4 py-3.5">
            <h2 className="mb-2 text-[14px] font-semibold">Reuniões por dia</h2>
            <DailyChart daily={m.daily} />
          </Card>

          <div className="mt-4 grid gap-3 md:grid-cols-3">
            <Breakdown title="Falhas por motivo" data={m.meetings.failuresByErrorCode} empty="Nenhuma falha no período." />
            <Breakdown title="Reuniões por origem" data={m.meetings.bySource} empty="Nenhuma reunião no período." />
            <Card className="px-4 py-3.5">
              <h2 className="text-[14px] font-semibold">Feedback e cota</h2>
              <dl className="mt-2 space-y-1.5 text-[13px]">
                <div className="flex justify-between"><dt className="text-ink-2">Feedbacks</dt><dd className="font-semibold">{m.feedback.count}</dd></div>
                <div className="flex justify-between"><dt className="text-ink-2">Nota média</dt><dd className="font-semibold">{num(m.feedback.avgRating)}</dd></div>
                <div className="flex justify-between"><dt className="text-ink-2">Áudio médio</dt><dd className="font-semibold">{m.processing.avgAudioMinutes == null ? "—" : `${num(m.processing.avgAudioMinutes)} min`}</dd></div>
                <div className="flex justify-between"><dt className="text-ink-2">Groq hoje</dt><dd className="font-semibold">{Math.round(m.usage.groqAudioSecondsToday / 60)} de {Math.round(m.usage.groqAudioDailyQuotaSeconds / 60)} min</dd></div>
              </dl>
            </Card>
          </div>
        </div>
      )}
      {m && <AdminFeedbackView porTela={m.feedback.byContext ?? []} />}
      <AdminWaitlistView />
      <AdminInvitesView />
    </>
  );
}
