"use client";

import { useState } from "react";
import { ApiError, api } from "@/lib/api";
import { clock } from "@/lib/format";
import type { Integration, IntegrationId, Team, TeamInvite, TeamMember } from "@/lib/types";
import { useLoad } from "@/lib/useLoad";
import { useApp } from "./AppProvider";
import { INTEGRATION_NAMES } from "./ExportModal";
import { Button, Card, Modal, Notice, Skeleton, Spinner, inputClass } from "./ui";

const head = "flex items-center justify-between border-b border-line px-5 py-3";
const ROLE = { dono: "Dono", membro: "Membro" } as const;
const when = (iso: string) => new Date(iso).toLocaleDateString("pt-BR", { day: "numeric", month: "short", year: "numeric" }).replace(/\./g, "");

/* ---------------------------------------------------------------- Convites de equipe (aceitar e recusar) */
export function TeamInvitesList({ invites, onDone, className }: { invites: TeamInvite[]; onDone: () => void; className?: string }) {
  const { toast } = useApp();
  const [busy, setBusy] = useState("");
  async function act(i: TeamInvite, accept: boolean) {
    setBusy(i.id);
    try {
      if (accept) {
        await api.acceptTeamInvite(i.id);
        toast({ text: `Você entrou na equipe ${i.teamName}`, tone: "ok" });
      } else {
        await api.declineTeamInvite(i.id);
        toast({ text: "Convite recusado", tone: "ok" });
      }
      onDone();
    } catch (e) {
      toast({ text: e instanceof ApiError && e.status === 404 ? "Este convite não existe mais." : "Não foi possível responder ao convite. Tente de novo.", tone: "err" });
      onDone();
    }
    setBusy("");
  }
  if (!invites.length) return null;
  return (
    <ul className={className} aria-label="Convites de equipe">
      {invites.map((i) => (
        <li key={i.id} className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-azul-line bg-azul-soft px-4 py-3">
          <p className="min-w-0 text-[13px]"><strong className="font-semibold">{i.invitedByName ?? "Alguém"}</strong> convidou você para a equipe <strong className="font-semibold">{i.teamName}</strong>.</p>
          <div className="flex gap-2">
            <Button size="sm" variant="secondary" disabled={busy === i.id} onClick={() => void act(i, false)}>Recusar</Button>
            <Button size="sm" disabled={busy === i.id} onClick={() => void act(i, true)}>{busy === i.id ? <Spinner /> : null} Aceitar</Button>
          </div>
        </li>
      ))}
    </ul>
  );
}

/* ---------------------------------------------------------------- Equipes */
export function TeamsCard() {
  const { toast, me } = useApp();
  const teams = useLoad(() => api.listTeams(), "equipes");
  const invites = useLoad(() => api.myTeamInvites(), "convites");
  const [name, setName] = useState("");
  const [busy, setBusy] = useState(false);
  const [open, setOpen] = useState<Team | null>(null);
  const reload = () => { teams.reload(); invites.reload(); };

  async function create() {
    const v = name.trim();
    if (!v) return;
    setBusy(true);
    try {
      await api.createTeam(v);
      setName("");
      teams.reload();
    } catch (e) {
      toast({ text: e instanceof ApiError ? e.message : "Não foi possível criar a equipe.", tone: "err" });
    }
    setBusy(false);
  }
  return (
    <Card id="equipes" className="scroll-mt-20" aria-labelledby="eq-t">
      <div className={head}><h2 id="eq-t" className="text-[14px] font-semibold">Equipes</h2></div>
      <div className="px-5 py-4">
        <p className="text-[12px] leading-[1.5] text-mute">Uma equipe é uma pasta compartilhada. Quem é da equipe lê as reuniões que você compartilhar com ela (transcrição, resumo e tarefas). O áudio fica sempre só com quem gravou.</p>
        <TeamInvitesList invites={invites.data ?? []} onDone={reload} className="mt-4 flex flex-col gap-2" />
        {teams.loading && !teams.data ? (
          <Skeleton className="mt-4 h-12" />
        ) : teams.error ? (
          <Notice tone="error" className="mt-4">Não foi possível carregar suas equipes.</Notice>
        ) : (
          <ul className="mt-2 divide-y divide-line">
            {(teams.data ?? []).map((t) => (
              <li key={t.id} className="flex items-center justify-between gap-4 py-3">
                <div className="min-w-0">
                  <p className="truncate text-[13px] font-medium">{t.name}</p>
                  <p className="text-[12px] text-mute">{t.memberCount === 1 ? "1 pessoa" : `${t.memberCount} pessoas`} · {ROLE[t.role]}</p>
                </div>
                <Button size="sm" variant="secondary" onClick={() => setOpen(t)}>Gerenciar</Button>
              </li>
            ))}
            {teams.data?.length === 0 && <li className="py-3 text-[13px] text-mute">Você ainda não está em nenhuma equipe.</li>}
          </ul>
        )}
        <form className="mt-3 flex gap-2" onSubmit={(e) => { e.preventDefault(); void create(); }}>
          <input value={name} onChange={(e) => setName(e.target.value)} maxLength={80} placeholder="Nome da nova equipe" aria-label="Nome da nova equipe" className={inputClass} />
          <Button type="submit" variant="secondary" disabled={busy || !name.trim()}>{busy ? <Spinner /> : null} Criar</Button>
        </form>
      </div>
      {open && <TeamModal team={open} myEmail={me?.email ?? ""} onClose={() => setOpen(null)} onChanged={() => { setOpen(null); teams.reload(); }} onRenamed={() => teams.reload()} />}
    </Card>
  );
}

function TeamModal({ team, myEmail, onClose, onChanged, onRenamed }: { team: Team; myEmail: string; onClose: () => void; onChanged: () => void; onRenamed: () => void }) {
  const { toast } = useApp();
  const members = useLoad<TeamMember[]>(() => api.teamMembers(team.id), `membros|${team.id}`);
  const owner = team.role === "dono";
  // Convites pendentes só existem para a dona; quem é membro não chama a rota (a API responde 403).
  const pending = useLoad<TeamInvite[]>(() => (owner ? api.teamPendingInvites(team.id) : Promise.resolve([])), `convites-equipe|${team.id}`);
  const [title, setTitle] = useState(team.name);
  const [newName, setNewName] = useState(team.name);
  const [renaming, setRenaming] = useState(false);
  const [email, setEmail] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [sent, setSent] = useState("");
  const me = members.data?.find((m) => m.email.toLowerCase() === myEmail.toLowerCase());

  async function rename() {
    const v = newName.trim();
    if (!v || v === title) return;
    setRenaming(true);
    setError("");
    try {
      const t = await api.renameTeam(team.id, v);
      setTitle(t.name);
      setNewName(t.name);
      toast({ text: "Nome da equipe atualizado", tone: "ok" });
      onRenamed();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível renomear a equipe.");
    }
    setRenaming(false);
  }
  async function cancelInvite(i: TeamInvite) {
    setError("");
    try {
      await api.cancelTeamInvite(team.id, i.id);
      pending.setData((d) => d?.filter((x) => x.id !== i.id));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível cancelar o convite.");
    }
  }

  async function invite() {
    setBusy(true);
    setError("");
    setSent("");
    try {
      await api.inviteToTeam(team.id, email.trim());
      setSent(email.trim());
      setEmail("");
      pending.reload();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível enviar o convite. Tente de novo.");
    }
    setBusy(false);
  }
  async function leave() {
    if (!me) return;
    try {
      await api.removeTeamMember(team.id, me.userId);
      toast({ text: `Você saiu da equipe ${team.name}`, tone: "ok" });
      onChanged();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível sair da equipe.");
    }
  }
  async function remove(m: TeamMember) {
    try {
      await api.removeTeamMember(team.id, m.userId);
      members.reload();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível remover.");
    }
  }
  async function del() {
    try {
      await api.deleteTeam(team.id);
      toast({ text: "Equipe apagada", tone: "ok" });
      onChanged();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível apagar a equipe.");
    }
  }
  return (
    <Modal open onClose={onClose} title={title} width={520}>
      <p className="-mt-3 mb-4 text-[13px] text-ink-2">Você é {owner ? "o dono" : "membro"} desta equipe.</p>
      {members.loading && !members.data ? <Skeleton className="h-20" /> : (
        <ul className="divide-y divide-line">
          {(members.data ?? []).map((m) => (
            <li key={m.userId} className="flex items-center justify-between gap-3 py-2.5">
              <div className="min-w-0">
                <p className="truncate text-[13px] font-medium">{m.name ?? m.email}</p>
                <p className="truncate text-[12px] text-mute">{m.name ? `${m.email} · ` : ""}{ROLE[m.role]} · desde {when(m.joinedAt)}</p>
              </div>
              {owner && m.role !== "dono" && <Button size="sm" variant="secondary" onClick={() => void remove(m)}>Remover</Button>}
            </li>
          ))}
        </ul>
      )}
      {owner && (pending.data?.length ?? 0) > 0 && (
        <div className="mt-4">
          <p className="mb-1.5 text-[13px] font-semibold">Convites pendentes</p>
          <ul className="divide-y divide-line">
            {(pending.data ?? []).map((i) => (
              <li key={i.id} className="flex items-center justify-between gap-3 py-2">
                <div className="min-w-0">
                  <p className="truncate text-[13px]">{i.email}</p>
                  <p className="text-[12px] text-mute">Enviado em {when(i.createdAt)}</p>
                </div>
                <Button size="sm" variant="secondary" onClick={() => void cancelInvite(i)}>Cancelar convite</Button>
              </li>
            ))}
          </ul>
        </div>
      )}
      {owner && (
        <form className="mt-4" onSubmit={(e) => { e.preventDefault(); void rename(); }}>
          <label className="mb-1.5 block text-[13px] font-semibold" htmlFor="nome-equipe">Nome da equipe</label>
          <div className="flex gap-2">
            <input id="nome-equipe" value={newName} onChange={(e) => setNewName(e.target.value)} maxLength={80} className={inputClass} />
            <Button type="submit" variant="secondary" disabled={renaming || !newName.trim() || newName.trim() === title}>{renaming ? <Spinner /> : null} Renomear</Button>
          </div>
        </form>
      )}
      {owner && (
        <form className="mt-4" onSubmit={(e) => { e.preventDefault(); void invite(); }}>
          <label className="mb-1.5 block text-[13px] font-semibold" htmlFor="convite-equipe">Convidar por e-mail</label>
          <div className="flex gap-2">
            <input id="convite-equipe" type="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="nome@empresa.com" className={inputClass} />
            <Button type="submit" disabled={busy || !email.trim()}>{busy ? <Spinner /> : null} Convidar</Button>
          </div>
          {sent && <p className="mt-2 text-[12px] text-ok" aria-live="polite">Convite enviado para {sent}.</p>}
        </form>
      )}
      {error && <Notice tone="error" className="mt-4">{error}</Notice>}
      <div className="mt-6 flex justify-between gap-2">
        {owner ? <Button variant="dangerOutline" onClick={() => void del()}>Apagar equipe</Button> : <Button variant="dangerOutline" disabled={!me} onClick={() => void leave()}>Sair da equipe</Button>}
        <Button variant="secondary" onClick={onClose}>Fechar</Button>
      </div>
    </Modal>
  );
}

/* ---------------------------------------------------------------- Integrações */
export function IntegrationsCard({ reloadKey = 0 }: { reloadKey?: number }) {
  const { toast } = useApp();
  const { data, loading, error, reload } = useLoad<Integration[]>(() => api.integrations(), `integracoes|${reloadKey}`);
  const [busy, setBusy] = useState<IntegrationId | null>(null);

  async function connect(tipo: IntegrationId) {
    setBusy(tipo);
    try {
      const url = await api.connectIntegration(tipo);
      if (url) {
        window.location.assign(url);
        return;
      }
      reload();
    } catch (e) {
      toast({ text: e instanceof ApiError && e.status === 503 ? "Este serviço ainda não está disponível." : "Não foi possível conectar agora. Tente de novo.", tone: "err" });
    }
    setBusy(null);
  }
  async function disconnect(tipo: IntegrationId) {
    setBusy(tipo);
    try {
      await api.disconnectIntegration(tipo);
      reload();
    } catch {
      toast({ text: "Não foi possível desconectar agora.", tone: "err" });
    }
    setBusy(null);
  }
  return (
    <Card id="integracoes" className="scroll-mt-20" aria-labelledby="int-t">
      <div className={head}><h2 id="int-t" className="text-[14px] font-semibold">Integrações</h2></div>
      <p className="px-5 pt-4 text-[12px] leading-[1.5] text-mute">Conecte uma vez e envie as tarefas pendentes ou o resumo de cada reunião pronta pelo botão “Enviar para…”. A Ouvira guarda só o token de acesso, cifrado, e você pode desconectar quando quiser.</p>
      {loading && !data ? <Skeleton className="m-5 h-24" /> : error ? <Notice tone="error" className="m-5">Não foi possível carregar as integrações.</Notice> : (
        <ul className="divide-y divide-line px-5">
          {(data ?? []).map((i) => (
            <li key={i.tipo} className="flex items-center justify-between gap-4 py-3.5">
              <div className="min-w-0">
                <p className="text-[13px] font-medium">{INTEGRATION_NAMES[i.tipo] ?? i.name}</p>
                <p className="truncate text-[12px] text-mute">{!i.available ? "Ainda não disponível" : i.connected ? `Conectado${i.account ? ` · ${i.account}` : ""}` : "Não conectado"}</p>
              </div>
              {!i.available ? null : i.connected ? (
                <Button size="sm" variant="secondary" disabled={busy === i.tipo} onClick={() => void disconnect(i.tipo)}>Desconectar</Button>
              ) : (
                <Button size="sm" disabled={busy === i.tipo} onClick={() => void connect(i.tipo)}>{busy === i.tipo ? <Spinner /> : null} Conectar</Button>
              )}
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}

/* ---------------------------------------------------------------- Coaching Trends */
const PERIODS = [4, 12, 26] as const;
type Metric = { key: "wordsPerMinute" | "fillersPerMinute" | "longestMonologueSec" | "interruptionsMade" | "engagement" | "sentiment"; title: string; hint: string; fmt: (v: number) => string };
const nf = (v: number, d = 1) => v.toLocaleString("pt-BR", { minimumFractionDigits: d, maximumFractionDigits: d });
const METRICS: Metric[] = [
  { key: "wordsPerMinute", title: "Ritmo", hint: "palavras por minuto", fmt: (v) => `${nf(v, 0)} pal/min` },
  { key: "fillersPerMinute", title: "Vícios de linguagem", hint: "por minuto; menos é melhor", fmt: (v) => `${nf(v)}/min` },
  { key: "longestMonologueSec", title: "Maior monólogo", hint: "menos é melhor", fmt: (v) => clock(Math.round(v)) },
  { key: "interruptionsMade", title: "Interrupções feitas", hint: "por reunião", fmt: (v) => nf(v) },
  { key: "engagement", title: "Engajamento", hint: "0 a 100, estimado pela fala", fmt: (v) => nf(v, 0) },
  { key: "sentiment", title: "Sentimento", hint: "-1 a 1, estimado pela fala", fmt: (v) => `${v > 0 ? "+" : ""}${nf(v, 2)}` },
];

/** Linha simples em SVG puro; semanas sem reunião (nulas) quebram a linha. */
function Sparkline({ points, label }: { points: (number | null)[]; label: string }) {
  const W = 220, H = 48, P = 4;
  const vals = points.filter((v): v is number => v !== null);
  if (vals.length === 0) return <div className="grid h-12 place-items-center rounded-md bg-bg text-[11px] text-mute">Sem dados</div>;
  const min = Math.min(...vals), max = Math.max(...vals), span = max - min || 1;
  const x = (i: number) => P + (points.length === 1 ? (W - 2 * P) / 2 : (i * (W - 2 * P)) / (points.length - 1));
  const y = (v: number) => H - P - ((v - min) / span) * (H - 2 * P);
  let d = "", pen = false;
  points.forEach((v, i) => {
    if (v === null) { pen = false; return; }
    d += `${pen ? "L" : "M"}${x(i).toFixed(1)} ${y(v).toFixed(1)} `;
    pen = true;
  });
  const lastIdx = points.reduce((acc, v, i) => (v !== null ? i : acc), -1);
  return (
    <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label={label} className="h-12 w-full text-azul">
      <path d={d} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
      {points.map((v, i) => v !== null && <circle key={i} cx={x(i)} cy={y(v)} r={i === lastIdx ? 3 : 1.8} fill="currentColor" />)}
    </svg>
  );
}

export function CoachTrendsCard() {
  const [weeks, setWeeks] = useState<number>(12);
  const { data, loading, error } = useLoad(() => api.coachWeekly(weeks), `coach-trends|${weeks}`);
  const withData = data?.series.filter((w) => w.meetings > 0) ?? [];
  return (
    <Card id="coach" className="scroll-mt-20" aria-labelledby="coach-tt">
      <div className={`${head} flex-wrap gap-2`}>
        <h2 id="coach-tt" className="text-[14px] font-semibold">Coaching Trends</h2>
        <div role="group" aria-label="Período" className="flex gap-1">
          {PERIODS.map((p) => (
            <button key={p} type="button" aria-pressed={weeks === p} onClick={() => setWeeks(p)} className={`h-7 rounded-md px-2.5 text-[12px] font-semibold ${weeks === p ? "bg-navy text-white" : "text-ink-2 hover:bg-sand"}`}>{p} semanas</button>
          ))}
        </div>
      </div>
      {loading && !data ? <Skeleton className="m-5 h-24" /> : error || !data ? <Notice tone="error" className="m-5">Não foi possível carregar o coach agora.</Notice> : withData.length === 0 ? (
        <p className="px-5 py-4 text-[13px] text-mute">Quando você tiver reuniões prontas neste período, a evolução semana a semana aparece aqui.</p>
      ) : (
        <div className="px-5 py-4">
          <p className="text-[12px] leading-[1.5] text-mute">{data.note} Só você vê estes números; engajamento e sentimento são estimativas a partir da fala.</p>
          <ul className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {METRICS.map((mt) => {
              const pts = data.series.map((w) => w[mt.key]);
              const last = [...pts].reverse().find((v): v is number => v !== null);
              return (
                <li key={mt.key} className="rounded-md bg-bg px-3 py-2.5">
                  <div className="flex items-baseline justify-between gap-2">
                    <span className="text-[12px] font-semibold text-ink-2">{mt.title}</span>
                    <span className="text-[14px] font-semibold tabular-nums">{last === undefined ? "" : mt.fmt(last)}</span>
                  </div>
                  <Sparkline points={pts} label={`${mt.title} por semana, últimas ${data.weeks} semanas`} />
                  <p className="text-[11px] text-mute">{mt.hint}</p>
                </li>
              );
            })}
          </ul>
          <p className="mt-3 text-[11px] text-mute">Um ponto por semana (segunda-feira), de {when(`${data.series[0].weekStart}T12:00:00`)} até {when(`${data.series[data.series.length - 1].weekStart}T12:00:00`)}. Semana sem reunião fica em branco.</p>
        </div>
      )}
    </Card>
  );
}
