"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { ApiError, api } from "@/lib/api";
import type { AutoJoinRule, BotSession, BotStatus, CalendarConnection, CalendarEvent, CalendarId } from "@/lib/types";
import { agruparPorSerie } from "@/lib/agendaSeries";
import { erroEmails, lerEmails } from "@/lib/emailsParticipantes";
import { useLoad } from "@/lib/useLoad";
import { cx } from "@/components/ui/primitives";
import { useApp } from "./AppProvider";
import { ContinueOnboardingNotice } from "./OnboardingConnections";
import { Button, Card, EmptyState, Notice, PageHeader, SectionLabel, SkeletonRows, Spinner, Switch, inputClass } from "./ui";
import { GoogleUnverifiedNote } from "./GoogleUnverifiedNote";

const head = "flex items-center justify-between gap-3 border-b border-line px-5 py-3";

/** Chip do robô: rótulo em PT-BR e cor (só tokens da paleta; falantes nunca em azul, mas aqui é ação/estado). */
const BOT_CHIP: Record<BotStatus, { label: string; cls: string; pulse?: boolean }> = {
  AGENDADO: { label: "Agendado", cls: "bg-neutral-soft text-ink-2" },
  ENTRANDO: { label: "Entrando", cls: "bg-warn-soft text-warn", pulse: true },
  SALA_DE_ESPERA: { label: "Aguardando admissão", cls: "bg-warn-soft text-warn", pulse: true },
  GRAVANDO: { label: "Gravando", cls: "bg-azul-soft text-azul-2", pulse: true },
  PROCESSANDO: { label: "Processando", cls: "bg-azul-soft text-azul-2", pulse: true },
  CONCLUIDO: { label: "Pronta", cls: "bg-ok-soft text-ok" },
  NAO_ADMITIDO: { label: "Não admitido", cls: "bg-err-soft text-err" },
  REMOVIDO: { label: "Removido da chamada", cls: "bg-neutral-soft text-ink-2" },
  OPT_OUT: { label: "Saiu a pedido", cls: "bg-neutral-soft text-ink-2" },
  CANCELADO: { label: "Cancelado", cls: "bg-neutral-soft text-ink-2" },
  LIMITE: { label: "Sem vaga", cls: "bg-warn-soft text-warn" },
  ERRO: { label: "Erro", cls: "bg-err-soft text-err" },
};

/**
 * Robô como convidado (#466): com o e-mail dele no convite, o Meet deixa entrar direto, sem sala de espera.
 * Só aparece quando a API devolve o e-mail (BOT_INVITE_EMAIL configurado).
 */
function InviteEmailTip({ email }: { email: string }) {
  const { toast } = useApp();
  async function copyEmail() {
    try {
      await navigator.clipboard.writeText(email);
      toast({ text: "E-mail do robô copiado.", tone: "ok" });
    } catch {
      toast({ text: "Não foi possível copiar. Selecione o e-mail e copie à mão.", tone: "err" });
    }
  }
  return (
    <div className="border-t border-line px-5 py-3">
      <p className="text-[13px] font-medium">Para o robô entrar sem esperar</p>
      <p className="mt-0.5 text-[12px] leading-[1.5] text-mute">
        Nas reuniões que você organiza, adicione este e-mail como convidado. Assim o robô entra direto, sem ninguém precisar admitir. Sem ele no convite, o robô pede para entrar, como sempre.
      </p>
      <div className="mt-2 flex flex-wrap items-center gap-2">
        <code className="select-all rounded-md bg-bg px-2 py-1 text-[12.5px] text-ink-2">{email}</code>
        <Button variant="secondary" size="sm" onClick={() => void copyEmail()}>Copiar</Button>
      </div>
    </div>
  );
}

export function BotChip({ status, className }: { status: BotStatus; className?: string }) {
  const { label, cls, pulse } = BOT_CHIP[status];
  return (
    <span className={cx("inline-flex h-[22px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded px-2.5 text-[12px] font-medium", cls, className)}>
      <span aria-hidden className={cx("size-1.5 rounded-full bg-current", pulse && "animate-pulse motion-reduce:animate-none")} />
      {label}
    </span>
  );
}

const RULES: { id: AutoJoinRule; label: string; hint: string }[] = [
  { id: "TODAS", label: "Em todas as reuniões com link", hint: "Meet e Teams da sua agenda, organizadas por você ou não." },
  { id: "ORGANIZO", label: "Só nas que eu organizo", hint: "Reuniões em que você é a pessoa organizadora." },
  { id: "EXTERNOS", label: "Só com convidados de fora da empresa", hint: "Clientes, fornecedores e candidatos; reuniões internas ficam de fora." },
  { id: "NENHUMA", label: "Em nenhuma (eu mando o robô na hora)", hint: "O robô só entra onde você ligar “Ouvira entra” ou colar o link." },
];

const timeFmt = (iso: string) => {
  const d = new Date(iso);
  const hm = `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  const today = new Date();
  const dayDiff = Math.round((new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime() - new Date(today.getFullYear(), today.getMonth(), today.getDate()).getTime()) / 86400000);
  const day = dayDiff === 0 ? "Hoje" : dayDiff === 1 ? "Amanhã" : d.toLocaleDateString("pt-BR", { weekday: "short", day: "numeric", month: "short" }).replace(/\./g, "");
  return `${day}, ${hm}`;
};

const RETURN_TEXT: Record<string, { tone: "ok" | "warn" | "error"; text: (n: string) => string }> = {
  ok: { tone: "ok", text: (n) => `${n} conectado. Suas próximas reuniões já aparecem abaixo.` },
  negado: { tone: "warn", text: (n) => `A conexão com ${n} foi cancelada. Nada foi conectado; você pode tentar de novo.` },
  erro: { tone: "error", text: (n) => `Não foi possível conectar ${n} agora. Tente de novo; se continuar, fale com o suporte.` },
};

/** Agenda: conectar Google/Outlook, escolher quando o robô entra, ver as próximas reuniões e mandar o robô na hora. */
export function AgendaView() {
  const params = useSearchParams();
  const { toast } = useApp();
  const tipoParam = params.get("tipo");
  const statusParam = params.get("status");
  const conns = useLoad<CalendarConnection[]>(() => api.calendarConnections(), "agenda-conexoes");
  const events = useLoad<CalendarEvent[]>(() => api.calendarEvents(), "agenda-eventos");
  const settings = useLoad(() => api.botSettings(), "agenda-config");
  const sessions = useLoad<BotSession[]>(() => api.botSessions(), "agenda-sessoes");
  const [busy, setBusy] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [rule, setRule] = useState<AutoJoinRule | null>(null);
  const [url, setUrl] = useState("");
  const [sending, setSending] = useState(false);
  const [joinError, setJoinError] = useState("");
  const [emails, setEmails] = useState("");
  const [emailsError, setEmailsError] = useState("");

  const { reload: reloadEvents } = events;
  const { reload: reloadSessions } = sessions;
  // o estado do robô muda sozinho (entrando, gravando...): atualiza a cada 15 s enquanto a aba está aberta
  useEffect(() => {
    const iv = setInterval(() => {
      if (document.visibilityState === "visible") {
        reloadEvents();
        reloadSessions();
      }
    }, 15000);
    return () => clearInterval(iv);
  }, [reloadEvents, reloadSessions]);

  const anyConnected = (conns.data ?? []).some((c) => c.connected);
  const current = rule ?? settings.data?.rule ?? "TODAS";
  const returnNote = statusParam && RETURN_TEXT[statusParam] ? RETURN_TEXT[statusParam] : null;
  const returnName = (conns.data ?? []).find((c) => c.tipo === tipoParam)?.label ?? "a agenda";

  async function connect(tipo: CalendarId) {
    setBusy(tipo);
    try {
      const to = await api.connectCalendar(tipo);
      if (to) {
        window.location.assign(to);
        return;
      }
      conns.reload();
      events.reload();
    } catch (e) {
      toast({ text: e instanceof ApiError && e.status === 503 ? "Esta agenda ainda não está disponível neste servidor." : "Não foi possível conectar agora. Tente de novo.", tone: "err" });
    }
    setBusy(null);
  }
  async function disconnect(tipo: CalendarId) {
    setBusy(tipo);
    try {
      await api.disconnectCalendar(tipo);
      conns.reload();
      events.reload();
    } catch {
      toast({ text: "Não foi possível desconectar agora.", tone: "err" });
    }
    setBusy(null);
  }
  async function refresh() {
    setRefreshing(true);
    try {
      await api.syncCalendar();
      events.reload();
      conns.reload();
    } catch {
      toast({ text: "Não foi possível atualizar a agenda agora.", tone: "err" });
    }
    setRefreshing(false);
  }
  async function pickRule(next: AutoJoinRule) {
    setRule(next);
    try {
      await api.saveBotRule(next);
      events.reload();
      toast({ text: "Regra salva", tone: "ok" });
    } catch {
      setRule(null);
      toast({ text: "Não foi possível salvar a regra agora.", tone: "err" });
    }
  }
  async function toggle(ev: CalendarEvent, value: boolean | null) {
    setBusy(`ev-${ev.id}`);
    try {
      await api.setEventAutoJoin(ev.id, value);
      events.reload();
    } catch {
      toast({ text: "Não foi possível mudar esta reunião agora.", tone: "err" });
    }
    setBusy(null);
  }
  async function inviteBot(ev: CalendarEvent, invited: boolean) {
    setBusy(`convite-${ev.id}`);
    try {
      await api.setEventBotInvite(ev.id, invited);
      events.reload();
      toast({ text: invited ? "Robô adicionado ao convite. Ninguém foi avisado." : "Robô tirado do convite.", tone: "ok" });
    } catch (e) {
      toast({ text: e instanceof ApiError && e.status === 409 ? e.message : "Não foi possível mudar o convite agora.", tone: "err" });
    }
    setBusy(null);
  }
  async function toggleSeries(ev: CalendarEvent, value: boolean | null) {
    setBusy(`serie-${ev.seriesId}`);
    try {
      await api.setSeriesAutoJoin(ev.id, value);
      events.reload();
    } catch {
      toast({ text: "Não foi possível mudar esta série agora.", tone: "err" });
    }
    setBusy(null);
  }
  async function sendNow(e: React.FormEvent) {
    e.preventDefault();
    setJoinError("");
    const lidos = lerEmails(emails);
    const erro = erroEmails(lidos);
    setEmailsError(erro ?? "");
    if (erro) return;
    setSending(true);
    try {
      await api.joinBot(url, lidos.emails);
      setUrl("");
      setEmails("");
      sessions.reload();
      toast({ text: "Robô a caminho. Ele pede para entrar e o anfitrião precisa admitir.", tone: "ok" });
    } catch (err) {
      setJoinError(err instanceof Error && err.message ? err.message : "Não foi possível enviar o robô agora. Confira o link e tente de novo.");
    }
    setSending(false);
  }
  async function removeBot(s: BotSession) {
    setBusy(`s-${s.id}`);
    try {
      await api.cancelBotSession(s.id);
      sessions.reload();
      events.reload();
      toast({ text: "Robô retirado desta reunião", tone: "ok" });
    } catch {
      toast({ text: "Não foi possível tirar o robô agora.", tone: "err" });
    }
    setBusy(null);
  }

  return (
    <div>
      <PageHeader title="Agenda" sub="O Ouvira Notetaker entra nas suas reuniões do Meet e do Teams, grava e entrega a transcrição e o resumo, sem você apertar nada." />
      <div className="grid max-w-[900px] gap-4">
        <ContinueOnboardingNotice />
        {returnNote && statusParam && <Notice tone={returnNote.tone}>{returnNote.text(returnName)}</Notice>}

        {/* ---- agendas conectadas */}
        <Card aria-labelledby="ag-conn">
          <div className={head}>
            <h2 id="ag-conn" className="text-[14px] font-semibold">Agendas conectadas</h2>
            {anyConnected && <Button size="sm" variant="secondary" disabled={refreshing} onClick={() => void refresh()}>{refreshing && <Spinner />} Atualizar agora</Button>}
          </div>
          <p className="px-5 pt-4 text-[12px] leading-[1.5] text-mute">O Ouvira lê os eventos e só muda um convite quando você pede: põe o robô como convidado nas reuniões que você organiza. O acesso fica cifrado e você pode desconectar quando quiser.</p>
          {(conns.data ?? []).some((c) => c.tipo === "google" && c.available && !c.connected) && <GoogleUnverifiedNote className="px-5 pt-2" />}
          {conns.loading && !conns.data ? <SkeletonRows rows={2} label="Carregando agendas" className="mt-2" /> : conns.error ? <Notice tone="error" className="m-5">Não foi possível carregar as agendas.</Notice> : (
            <ul className="divide-y divide-line px-5">
              {(conns.data ?? []).map((c) => (
                <li key={c.tipo} className="flex items-center justify-between gap-4 py-3.5">
                  <div className="min-w-0">
                    <p className="text-[13px] font-medium">{c.label}</p>
                    <p className="truncate text-[12px] text-mute">
                      {!c.available ? "Ainda não disponível neste servidor" : c.needsReconnect ? "O acesso expirou. Conecte de novo." : c.connected ? `Conectada${c.accountEmail ? ` · ${c.accountEmail}` : ""}` : "Não conectada"}
                    </p>
                    {c.connected && !c.needsReconnect && c.needsEditScope && (
                      <p className="mt-0.5 text-[12px] text-ink-2">Para pôr o robô no convite das suas reuniões, conecte de novo e aceite a permissão de mudar convidados.</p>
                    )}
                  </div>
                  {!c.available ? null : c.connected && !c.needsReconnect && c.needsEditScope ? (
                    <div className="flex shrink-0 gap-2">
                      <Button size="sm" disabled={busy === c.tipo} onClick={() => void connect(c.tipo)}>{busy === c.tipo && <Spinner />} Dar permissão</Button>
                      <Button size="sm" variant="secondary" disabled={busy === c.tipo} onClick={() => void disconnect(c.tipo)}>Desconectar</Button>
                    </div>
                  ) : c.connected && !c.needsReconnect ? (
                    <Button size="sm" variant="secondary" disabled={busy === c.tipo} onClick={() => void disconnect(c.tipo)}>Desconectar</Button>
                  ) : (
                    <Button size="sm" disabled={busy === c.tipo} onClick={() => void connect(c.tipo)}>{busy === c.tipo && <Spinner />} {c.needsReconnect ? "Reconectar" : "Conectar"}</Button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </Card>

        {/* ---- quando o robô entra */}
        <Card aria-labelledby="ag-regra">
          <div className={head}><h2 id="ag-regra" className="text-[14px] font-semibold">Quando o robô entra sozinho</h2></div>
          <div role="radiogroup" aria-labelledby="ag-regra" className="grid gap-1 p-3">
            {RULES.map((r) => (
              <label key={r.id} className={cx("flex cursor-pointer items-start gap-3 rounded-md px-3 py-2.5 transition-colors hover:bg-bg", current === r.id && "bg-azul-soft/60")}>
                <input type="radio" name="regra" value={r.id} checked={current === r.id} onChange={() => void pickRule(r.id)} className="mt-1 size-4 accent-azul" />
                <span>
                  <span className="block text-[13px] font-medium">{r.label}</span>
                  <span className="block text-[12px] text-mute">{r.hint}</span>
                </span>
              </label>
            ))}
          </div>
          <p className="border-t border-line px-5 py-3 text-[12px] leading-[1.5] text-mute">
            O robô entra cerca de 1 minuto antes, como convidado, e espera o anfitrião admitir. Ele avisa no chat que está gravando e qualquer pessoa pode mandá-lo embora digitando <span className="font-medium text-ink-2">/sair-ouvira</span>: ele sai e apaga tudo.
            {settings.data ? ` Até ${settings.data.maxConcurrent} robôs entram ao mesmo tempo; se todos estiverem ocupados, você recebe um aviso e pode usar a extensão.` : ""}
          </p>
          {settings.data?.inviteEmail && <InviteEmailTip email={settings.data.inviteEmail} />}
        </Card>

        {/* ---- enviar agora */}
        <Card aria-labelledby="ag-agora">
          <div className={head}><h2 id="ag-agora" className="text-[14px] font-semibold">Enviar robô agora</h2></div>
          <form onSubmit={(e) => void sendNow(e)} className="grid gap-2 p-5">
            <label htmlFor="ag-link" className="text-[12px] text-mute">Cole o link da reunião (Google Meet ou Microsoft Teams) que já está acontecendo ou vai começar.</label>
            <div className="flex flex-col gap-2 sm:flex-row">
              <input id="ag-link" type="url" inputMode="url" value={url} onChange={(e) => { setUrl(e.target.value); setJoinError(""); }} placeholder="https://meet.google.com/abc-defg-hij" className={inputClass} />
              <Button type="submit" disabled={sending || !url.trim()} className="shrink-0">{sending && <Spinner />} Enviar robô</Button>
            </div>
            <label htmlFor="ag-emails" className="mt-2 text-[12px] font-medium text-ink-2">E-mails dos participantes <span className="font-normal text-mute">(opcional)</span></label>
            <textarea
              id="ag-emails"
              rows={2}
              value={emails}
              onChange={(e) => { setEmails(e.target.value); setEmailsError(""); }}
              placeholder="ana@cliente.com, bruno@cliente.com"
              aria-describedby="ag-emails-dica"
              aria-invalid={emailsError ? true : undefined}
              className={cx(inputClass.replace("h-9 ", ""), "min-h-[60px] resize-y py-2 leading-[1.5]")}
            />
            <p id="ag-emails-dica" className="text-[12px] text-mute">
              Separe por vírgula ou linha. Depois da reunião, quem está nesta lista e o robô viu na chamada recebe a transcrição por e-mail. Quem não entrar na reunião não recebe.
            </p>
            {emailsError && <Notice tone="error">{emailsError}</Notice>}
            {joinError && <Notice tone="error">{joinError}</Notice>}
          </form>
        </Card>

        {/* ---- próximas reuniões */}
        <Card aria-labelledby="ag-prox">
          <div className={head}><h2 id="ag-prox" className="text-[14px] font-semibold">Próximas reuniões</h2></div>
          {(events.loading && !events.data) || (conns.loading && !conns.data) ? <SkeletonRows rows={3} label="Carregando reuniões da agenda" /> : events.error ? <Notice tone="error" className="m-5">Não foi possível carregar as reuniões da agenda.</Notice> : (events.data ?? []).length === 0 ? (
            <EmptyState marca={false} title={anyConnected ? "Nenhuma reunião com link pelos próximos dias" : "Conecte sua agenda"} text={anyConnected ? "Quando houver uma reunião do Meet ou do Teams, ela aparece aqui e o robô entra sozinho, de acordo com a regra." : "Conecte o Google Calendar ou o Outlook acima e o Ouvira passa a ver suas reuniões com link."} />
          ) : (
            <ul className="divide-y divide-line">
              {agruparPorSerie(events.data ?? []).map((it) => it.tipo === "avulsa" ? (
                <li key={it.evento.id} className="grid gap-2 px-5 py-3.5 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-center sm:gap-4">
                  <EventLine ev={it.evento} when={timeFmt(it.evento.startsAt)} title />
                  <EventActions ev={it.evento} onToggle={(v) => void toggle(it.evento, v)} />
                  <BotInviteLine ev={it.evento} busy={busy === `convite-${it.evento.id}`} onChange={(v) => void inviteBot(it.evento, v)} />
                  {it.evento.supported && it.evento.autoJoin !== null && (
                    <p className="text-[12px] text-mute sm:col-span-2">
                      Escolha feita só nesta reunião.{" "}
                      <button type="button" disabled={busy === `ev-${it.evento.id}`} onClick={() => void toggle(it.evento, null)} className="font-medium text-azul-2 hover:underline">Voltar à regra geral</button>
                    </p>
                  )}
                </li>
              ) : (
                <SeriesRow key={`serie-${it.seriesId}`} proxima={it.proxima} datas={it.datas} frequencia={it.frequencia} busy={busy}
                  onToggleSeries={(v) => void toggleSeries(it.proxima, v)} onToggleDate={(ev, v) => void toggle(ev, v)}
                  onInvite={(ev, v) => void inviteBot(ev, v)} />
              ))}
            </ul>
          )}
        </Card>

        {/* ---- robôs recentes */}
        <Card aria-labelledby="ag-recentes">
          <div className={head}><h2 id="ag-recentes" className="text-[14px] font-semibold">Robôs recentes</h2></div>
          {sessions.loading && !sessions.data ? <SkeletonRows rows={2} label="Carregando robôs recentes" /> : sessions.error && !sessions.data ? <Notice tone="error" className="m-5">Não foi possível carregar os robôs recentes.</Notice> : (sessions.data ?? []).length === 0 ? (
            <p className="px-5 py-6 text-[13px] text-mute">Quando o robô entrar numa reunião, o andamento aparece aqui.</p>
          ) : (
            <ul className="divide-y divide-line">
              {(sessions.data ?? []).map((s) => (
                <li key={s.id} className="grid gap-1 px-5 py-3.5 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-center sm:gap-4">
                  <div className="min-w-0">
                    <p className="truncate text-[13px] font-medium">{s.title || "Reunião"}</p>
                    <p className="text-[12px] text-mute">{timeFmt(s.startsAt)} · {s.platformLabel}{s.manual ? " · enviado por você" : ""}</p>
                    {s.detail && <p className={cx("mt-1 text-[12px]", s.status === "NAO_ADMITIDO" || s.status === "LIMITE" || s.status === "ERRO" ? "text-ink-2" : "text-mute")}>{s.detail}</p>}
                  </div>
                  <div className="flex items-center gap-3 sm:justify-end">
                    <BotChip status={s.status} />
                    {s.meetingId && <Link href={`/app/reuniao/?id=${encodeURIComponent(s.meetingId)}`} className="text-[12px] font-medium text-azul-2 hover:underline">Abrir reunião</Link>}
                    {["AGENDADO", "ENTRANDO", "SALA_DE_ESPERA", "GRAVANDO"].includes(s.status) && (
                      <Button size="sm" variant="secondary" disabled={busy === `s-${s.id}`} onClick={() => void removeBot(s)}>Tirar o robô</Button>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          )}
          <SectionLabel className="px-5 pb-4 pt-1 normal-case tracking-normal">Reuniões gravadas pelo robô aparecem na lista de reuniões com a origem “Robô”.</SectionLabel>
        </Card>
      </div>
    </div>
  );
}

/** Título (opcional), data, plataforma e avisos de uma reunião da agenda. */
function EventLine({ ev, when, title }: { ev: CalendarEvent; when: string; title?: boolean }) {
  return (
    <div className="min-w-0">
      {title && <p className="truncate text-[14px] font-medium">{ev.title || "Reunião sem título"}</p>}
      <p className={title ? "text-[12px] text-mute" : "text-[13px] text-ink-2"}>
        {when} · {ev.platformLabel}
        {ev.organizerSelf ? " · você organiza" : ""}
        {ev.externalGuests ? " · convidados de fora" : ""}
      </p>
      {ev.botDetail && <p className="mt-1 text-[12px] text-ink-2">{ev.botDetail}</p>}
      {!ev.supported && <p className="mt-1 text-[12px] text-mute">O robô ainda não entra no {ev.platformLabel}. Use a extensão do Chrome para gravar esta reunião.</p>}
    </div>
  );
}

/** Chip do robô, link para a reunião gravada e a chave "Ouvira entra" desta data. */
function EventActions({ ev, onToggle, label }: { ev: CalendarEvent; onToggle: (v: boolean) => void; label?: string }) {
  return (
    <div className="flex items-center gap-3 sm:justify-end">
      {ev.botStatus && <BotChip status={ev.botStatus} />}
      {ev.meetingId && <Link href={`/app/reuniao/?id=${encodeURIComponent(ev.meetingId)}`} className="text-[12px] font-medium text-azul-2 hover:underline">Abrir</Link>}
      {ev.supported && (
        <div className="flex items-center gap-2">
          <span className="text-[12px] text-ink-2" aria-hidden>Ouvira entra</span>
          <Switch checked={ev.willJoin} label={label ?? `Ouvira entra em ${ev.title || "esta reunião"}`} onChange={onToggle} />
        </div>
      )}
    </div>
  );
}

/**
 * "Pôr o robô no convite" (#472): só aparece em reunião que a pessoa organiza, com a permissão dada. Põe o e-mail do robô
 * na lista de convidados do evento, sem avisar ninguém, e o robô entra direto, sem sala de espera.
 */
function BotInviteLine({ ev, busy, onChange }: { ev: CalendarEvent; busy: boolean; onChange: (v: boolean) => void }) {
  if (ev.botInvited === null || ev.botInvited === undefined || !ev.supported) return null;
  return (
    <div className="flex items-center justify-between gap-3 rounded-md bg-bg px-3 py-2 sm:col-span-2">
      <p className="text-[12px] text-ink-2">
        {ev.botInvited ? "O robô está no convite e entra direto, sem sala de espera." : "Pôr o robô no convite: ele entra direto, sem ninguém precisar admitir. Os convidados não recebem aviso."}
      </p>
      <div className="flex shrink-0 items-center gap-2">
        {busy && <Spinner />}
        <span className="text-[12px] text-ink-2" aria-hidden>No convite</span>
        <Switch checked={ev.botInvited} label={`Robô no convite de ${ev.title || "esta reunião"}`} onChange={(v) => { if (!busy) onChange(v); }} />
      </div>
    </div>
  );
}

/**
 * Reunião repetida (#422): uma linha com o selo de frequência e a próxima data. A chave vale para a série toda,
 * inclusive as datas que ainda vão chegar; "Ver as datas" abre cada uma, e a escolha de uma data vence a da série.
 */
function SeriesRow({ proxima, datas, frequencia, busy, onToggleSeries, onToggleDate, onInvite }: {
  proxima: CalendarEvent; datas: CalendarEvent[]; frequencia: string; busy: string | null;
  onToggleSeries: (v: boolean | null) => void; onToggleDate: (ev: CalendarEvent, v: boolean | null) => void;
  onInvite: (ev: CalendarEvent, v: boolean) => void;
}) {
  const [aberta, setAberta] = useState(false);
  const nome = proxima.title || "Reunião sem título";
  // A chave da série mostra o que vale para as datas sem escolha própria.
  const daSerie = (datas.find((d) => d.autoJoin === null) ?? proxima).willJoin;
  const escolhaSerie = datas.find((d) => d.seriesAutoJoin !== null)?.seriesAutoJoin ?? null;
  const listaId = `serie-${proxima.seriesId}-datas`;
  return (
    <li className="grid gap-2 px-5 py-3.5 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-center sm:gap-4">
      <div className="min-w-0">
        <p className="flex min-w-0 items-center gap-2">
          <span className="truncate text-[14px] font-medium">{nome}</span>
          <span className="inline-flex h-5 shrink-0 items-center rounded bg-neutral-soft px-2 text-[11px] font-medium text-ink-2">{frequencia}</span>
        </p>
        <p className="text-[12px] text-mute">
          Próxima: {timeFmt(proxima.startsAt)} · {proxima.platformLabel}
          {proxima.organizerSelf ? " · você organiza" : ""}
          {proxima.externalGuests ? " · convidados de fora" : ""}
        </p>
        {proxima.botDetail && <p className="mt-1 text-[12px] text-ink-2">{proxima.botDetail}</p>}
        {!proxima.supported && <p className="mt-1 text-[12px] text-mute">O robô ainda não entra no {proxima.platformLabel}. Use a extensão do Chrome para gravar esta reunião.</p>}
      </div>
      <div className="flex items-center gap-3 sm:justify-end">
        {proxima.botStatus && <BotChip status={proxima.botStatus} />}
        {proxima.supported && (
          <div className="flex items-center gap-2">
            <span className="text-[12px] text-ink-2" aria-hidden>Ouvira entra</span>
            <Switch checked={daSerie} label={`Ouvira entra em todas as datas de ${nome}`} onChange={(v) => onToggleSeries(v)} />
          </div>
        )}
      </div>
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-[12px] text-mute sm:col-span-2">
        <button type="button" aria-expanded={aberta} aria-controls={listaId} onClick={() => setAberta((a) => !a)} className="font-medium text-azul-2 hover:underline">
          {aberta ? "Esconder as datas" : datas.length === 1 ? "Ver a data" : `Ver as ${datas.length} datas`}
        </button>
        {proxima.supported && escolhaSerie !== null && (
          <span>
            Escolha feita para a série toda.{" "}
            <button type="button" disabled={busy === `serie-${proxima.seriesId}`} onClick={() => onToggleSeries(null)} className="font-medium text-azul-2 hover:underline">Voltar à regra geral</button>
          </span>
        )}
      </div>
      {aberta && (
        <ul id={listaId} className="divide-y divide-line rounded-md border border-line sm:col-span-2">
          {datas.map((d) => (
            <li key={d.id} className="grid gap-2 px-4 py-2.5 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-center sm:gap-4">
              <EventLine ev={d} when={timeFmt(d.startsAt)} />
              <EventActions ev={d} label={`Ouvira entra em ${nome}, ${timeFmt(d.startsAt)}`} onToggle={(v) => onToggleDate(d, v)} />
              <BotInviteLine ev={d} busy={busy === `convite-${d.id}`} onChange={(v) => onInvite(d, v)} />
              {d.supported && d.autoJoin !== null && (
                <p className="text-[12px] text-mute sm:col-span-2">
                  Escolha feita só nesta data.{" "}
                  <button type="button" disabled={busy === `ev-${d.id}`} onClick={() => onToggleDate(d, null)} className="font-medium text-azul-2 hover:underline">{escolhaSerie === null ? "Voltar à regra geral" : "Voltar à escolha da série"}</button>
                </p>
              )}
            </li>
          ))}
        </ul>
      )}
    </li>
  );
}
