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
      {open && <TeamModal team={open} myEmail={me?.email ?? ""} onClose={() => setOpen(null)} onChanged={() => { setOpen(null); teams.reload(); }} />}
    </Card>
  );
}

function TeamModal({ team, myEmail, onClose, onChanged }: { team: Team; myEmail: string; onClose: () => void; onChanged: () => void }) {
  const { toast } = useApp();
  const members = useLoad<TeamMember[]>(() => api.teamMembers(team.id), `membros|${team.id}`);
  const [email, setEmail] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [sent, setSent] = useState("");
  const owner = team.role === "dono";
  const me = members.data?.find((m) => m.email.toLowerCase() === myEmail.toLowerCase());

  async function invite() {
    setBusy(true);
    setError("");
    setSent("");
    try {
      await api.inviteToTeam(team.id, email.trim());
      setSent(email.trim());
      setEmail("");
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
    <Modal open onClose={onClose} title={team.name} width={520}>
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
      <p className="px-5 pt-4 text-[12px] leading-[1.5] text-mute">Conecte uma vez e envie as tarefas pendentes ou o resumo de cada reunião pronta pelo botão “Enviar para…”. O Ouvira guarda só o token de acesso, cifrado, e você pode desconectar quando quiser.</p>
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

/* ---------------------------------------------------------------- Coach: evolução */
export function CoachTrendsCard() {
  const { data, loading, error } = useLoad(() => api.coachTrends(), "coach-tendencias");
  const n = (v: number, d = 1) => v.toLocaleString("pt-BR", { minimumFractionDigits: d, maximumFractionDigits: d });
  return (
    <Card id="coach" className="scroll-mt-20" aria-labelledby="coach-tt">
      <div className={head}><h2 id="coach-tt" className="text-[14px] font-semibold">Coach de fala: sua evolução</h2></div>
      {loading && !data ? <Skeleton className="m-5 h-24" /> : error || !data ? <Notice tone="error" className="m-5">Não foi possível carregar o coach agora.</Notice> : data.meetingsConsidered === 0 ? (
        <p className="px-5 py-4 text-[13px] text-mute">Quando você tiver reuniões prontas, a média das últimas 10 aparece aqui.</p>
      ) : (
        <div className="px-5 py-4">
          <p className="text-[12px] leading-[1.5] text-mute">{data.note} Base: {data.meetingsIdentified} de {data.meetingsConsidered} reuniões.</p>
          <dl className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-3">
            {([
              ["Ritmo", `${n(data.averages.wordsPerMinute, 0)} palavras/min`],
              ["Vícios de linguagem", `${n(data.averages.fillersPerMinute)}/min`],
              ["Maior monólogo", clock(Math.round(data.averages.longestMonologueSec))],
              ["Interrupções feitas", n(data.averages.interruptionsMade)],
              ["Interrupções recebidas", n(data.averages.interruptionsReceived)],
            ] as const).map(([k, v]) => (
              <div key={k} className="rounded-md bg-bg px-3 py-2"><dt className="text-[12px] text-mute">{k}</dt><dd className="text-[14px] font-semibold">{v}</dd></div>
            ))}
          </dl>
          {data.topFillers.length > 0 && <p className="mt-3 text-[12px] text-ink-2">Mais usados: {data.topFillers.map((f) => `“${f.term}” ${f.count}x`).join(", ")}.</p>}
        </div>
      )}
    </Card>
  );
}
