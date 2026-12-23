"use client";

import { useSearchParams } from "next/navigation";
import { useEffect, useMemo, useRef, useState, useSyncExternalStore } from "react";
import { ApiError, api } from "@/lib/api";
import type { AutoJoinRule, BotSession, CalendarConnection, CalendarEvent, CalendarId } from "@/lib/types";
import { chaveDia, juntarReunioes, lidaAte, mudaMes, porDia, semanaDe, somaDias, type Item } from "@/lib/agendaCalendario";
import { useLoad } from "@/lib/useLoad";
import { cx } from "@/components/ui/primitives";
import { useApp } from "./AppProvider";
import { ContinueOnboardingNotice } from "./OnboardingConnections";
import { AlertIcon, CheckIcon, ChevronIcon, ChevronLeftIcon, GearIcon, InfoIcon, LinkIcon } from "./icons";
import { Button, Modal, SkeletonRows, Spinner } from "./ui";
import { Ajustes, ConecteAgenda, type Conexoes } from "./agenda/Ajustes";
import { Calendario, type Modo } from "./agenda/Calendario";
import { EnviarRobo } from "./agenda/EnviarRobo";
import { Detalhe, PainelDia, PainelVazio, type Acoes } from "./agenda/Painel";
import { Aviso, Legenda, REGRAS, TOQUE } from "./agenda/sinais";
import { diaCurto, tituloDia, tituloMes, tituloSemana } from "./agenda/textos";

const RETURN_TEXT: Record<string, { tom: "ok" | "warn" | "error"; text: (n: string) => string }> = {
  ok: { tom: "ok", text: (n) => `${n} conectado. Suas próximas reuniões já aparecem no calendário.` },
  negado: { tom: "warn", text: (n) => `A conexão com ${n} foi cancelada. Nada foi conectado; você pode tentar de novo.` },
  erro: { tom: "error", text: (n) => `Não foi possível conectar ${n} agora. Tente de novo; se continuar, fale com o suporte.` },
};

const CELULAR = "(max-width: 767px)";
const assinaCelular = (cb: () => void) => {
  const m = window.matchMedia(CELULAR);
  m.addEventListener("change", cb);
  return () => m.removeEventListener("change", cb);
};
const lista = new Intl.ListFormat("pt-BR");

/** Agenda em calendário: o mês ou a semana, o dia escolhido ao lado (embaixo, no celular) e os controles do robô. */
export function AgendaView() {
  const params = useSearchParams();
  const { toast } = useApp();
  const tipoParam = params.get("tipo");
  const statusParam = params.get("status");
  const conns = useLoad<CalendarConnection[]>(() => api.calendarConnections(), "agenda-conexoes");
  const events = useLoad<CalendarEvent[]>(() => api.calendarEvents(), "agenda-eventos");
  const settings = useLoad(() => api.botSettings(), "agenda-config");
  const sessions = useLoad<BotSession[]>(() => api.botSessions(), "agenda-sessoes");
  const celular = useSyncExternalStore(assinaCelular, () => window.matchMedia(CELULAR).matches, () => false);
  const [agora, setAgora] = useState(() => new Date());
  const [sel, setSel] = useState(() => somaDias(new Date(), 0));
  const [modoEscolhido, setModo] = useState<Modo>("mes");
  const [aberta, setAberta] = useState<{ chave: string; sessao: string | null } | null>(null);
  const [ajustes, setAjustes] = useState(false);
  const [enviar, setEnviar] = useState(false);
  const [busy, setBusy] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [rule, setRule] = useState<AutoJoinRule | null>(null);
  const voltar = useRef<HTMLButtonElement>(null);
  const focoPendente = useRef<string | null>(null);

  const { reload: reloadEvents } = events;
  const { reload: reloadSessions } = sessions;
  // o estado do robô muda sozinho (entrando, gravando...): atualiza a cada 15 s enquanto a aba está aberta
  useEffect(() => {
    const iv = setInterval(() => {
      if (document.visibilityState === "visible") {
        setAgora(new Date());
        reloadEvents();
        reloadSessions();
      }
    }, 15000);
    return () => clearInterval(iv);
  }, [reloadEvents, reloadSessions]);

  const modo = celular ? "mes" : modoEscolhido;   // no celular não há visão de semana
  const itens = useMemo(() => juntarReunioes(events.data ?? [], sessions.data ?? []), [events.data, sessions.data]);
  const mapa = useMemo(() => porDia(itens), [itens]);
  // a reunião que termina sai dos eventos e continua como robô recente: o painel acompanha pela sessão
  const item = aberta ? itens.find((i) => i.chave === aberta.chave) ?? itens.find((i) => i.chave === `s-${aberta.sessao}`) ?? null : null;
  const serieAberta = item?.evento?.seriesId ?? null;

  const conectadas = (conns.data ?? []).filter((c) => c.connected);
  const anyConnected = conectadas.length > 0;
  const ativas = conectadas.filter((c) => !c.needsReconnect);
  const semAgenda = !!conns.data && !anyConnected;
  const limite = lidaAte(conns.data ?? []);
  const carregando = (events.loading && !events.data && !events.error) || (conns.loading && !conns.data && !conns.error);
  const semProximas = anyConnected && !events.error && !!events.data && events.data.length === 0;
  const current = rule ?? settings.data?.rule ?? "TODAS";
  const returnNote = statusParam ? RETURN_TEXT[statusParam] ?? null : null;
  const returnName = (conns.data ?? []).find((c) => c.tipo === tipoParam)?.label ?? "a agenda";
  const doDia = mapa.get(chaveDia(sel)) ?? [];
  const passado = chaveDia(sel) < chaveDia(agora);

  // Abrir leva o foco ao botão de voltar; voltar devolve o foco à reunião na lista do dia (no celular o diálogo cuida disso).
  const chaveAberta = item?.chave ?? null;
  useEffect(() => {
    if (celular) return;
    if (chaveAberta) voltar.current?.focus();
    else if (focoPendente.current) (document.getElementById(focoPendente.current) ?? document.getElementById("ag-dia"))?.focus();
    focoPendente.current = null;
  }, [chaveAberta, celular]);

  function irPara(d: Date) {
    setAberta(null);
    setSel(d);
  }
  function abrir(it: Item, dia: Date) {
    setSel(dia);
    setAberta({ chave: it.chave, sessao: it.evento?.sessionId ?? null });
  }
  function fechar() {
    focoPendente.current = aberta ? `ag-item-${aberta.chave}` : null;
    setAberta(null);
  }
  const andar = (n: number) => irPara(modo === "mes" ? mudaMes(sel, n, agora) : somaDias(sel, 7 * n));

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
      sessions.reload();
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
      sessions.reload();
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
      sessions.reload();
    } catch {
      toast({ text: "Não foi possível mudar esta série agora.", tone: "err" });
    }
    setBusy(null);
  }
  async function removeBot(sessaoId: string) {
    setBusy(`s-${sessaoId}`);
    try {
      await api.cancelBotSession(sessaoId);
      sessions.reload();
      events.reload();
      toast({ text: "Robô retirado desta reunião", tone: "ok" });
    } catch {
      toast({ text: "Não foi possível tirar o robô agora.", tone: "err" });
    }
    setBusy(null);
  }
  async function copyEmail(email: string) {
    try {
      await navigator.clipboard.writeText(email);
      toast({ text: "E-mail do robô copiado.", tone: "ok" });
    } catch {
      toast({ text: "Não foi possível copiar. Selecione o e-mail e copie à mão.", tone: "err" });
    }
  }
  function enviado() {
    setEnviar(false);
    irPara(somaDias(new Date(), 0));   // o andamento aparece no dia de hoje
    sessions.reload();
    toast({ text: "Robô a caminho. Ele pede para entrar e o anfitrião precisa admitir.", tone: "ok" });
  }

  const acoes: Acoes = {
    ocupado: busy, regra: current,
    evento: (ev, v) => void toggle(ev, v),
    serie: (ev, v) => void toggleSeries(ev, v),
    convite: (ev, v) => void inviteBot(ev, v),
    tirar: (id) => void removeBot(id),
    enviar: () => setEnviar(true),
    darPermissao: (ev) => {
      const c = conectadas.find((x) => x.tipo === ev.provider && !x.needsReconnect && x.needsEditScope);
      return c ? () => void connect(c.tipo) : null;
    },
  };
  const conexoes: Conexoes = {
    dados: conns.data, carregando: conns.loading, erro: !!conns.error, ocupado: busy, atualizando: refreshing,
    conectar: (t) => void connect(t), desconectar: (t) => void disconnect(t), atualizar: () => void refresh(),
  };

  const vazio = carregando ? <SkeletonRows rows={3} aside={false} label="Carregando reuniões da agenda" />
    : events.error && !events.data && !passado ? <PainelVazio titulo="Não foi possível carregar este dia" onEnviar={acoes.enviar}>Tente de novo daqui a pouco. Você ainda pode colar o link e mandar o robô.</PainelVazio>
    : semAgenda && !passado ? <PainelVazio titulo="Sem agenda conectada" onEnviar={acoes.enviar}>Você ainda pode mandar o robô para uma reunião do Meet ou do Teams: é só colar o link.</PainelVazio>
    : passado ? <PainelVazio titulo="Nenhuma reunião com o robô neste dia">Nos dias que já passaram aparecem só os robôs mais recentes.</PainelVazio>
    : limite && chaveDia(sel) > chaveDia(limite) ? <PainelVazio titulo="Agenda ainda não lida neste dia">A Ouvira leu a agenda até {diaCurto(limite)}. As reuniões deste dia aparecem quando ele chegar mais perto.</PainelVazio>
    : <PainelVazio titulo="Nenhuma reunião neste dia" onEnviar={acoes.enviar}>Vai entrar em uma que não está na agenda? Cole o link e mande o robô. Quando ele entrar, o andamento aparece aqui.</PainelVazio>;

  const detalhe = item && <Detalhe key={item.chave} it={item} hoje={agora} acoes={acoes} datas={serieAberta ? (events.data ?? []).filter((e) => e.seriesId === serieAberta) : []} />;
  const titulo = modo === "mes" ? tituloMes(sel) : tituloSemana(semanaDe(sel));
  const unidade = modo === "mes" ? "Mês" : "Semana";
  const sobreAGrade = "md:absolute md:left-1/2 md:z-10 md:w-[440px] md:-translate-x-1/2";
  // com reuniões na tela, o convite e o aviso não cobrem a grade
  const cobre = itens.length === 0;

  return (
    <div>
      <div className="grid gap-3 empty:hidden [&:not(:empty)]:mb-4">
        <ContinueOnboardingNotice />
        {returnNote && <Aviso tom={returnNote.tom}>{returnNote.text(returnName)}</Aviso>}
        {conectadas.filter((c) => c.needsReconnect).map((c) => (
          <Aviso key={c.tipo} tom="warn" acao={<Button size="sm" disabled={busy === c.tipo} onClick={() => void connect(c.tipo)} className={TOQUE}>{busy === c.tipo && <Spinner />} Reconectar</Button>}>O acesso ao {c.label} expirou. Conecte de novo.</Aviso>
        ))}
        {events.error && <Aviso tom="error">Não foi possível carregar as reuniões da agenda.</Aviso>}
        {conns.error && <Aviso tom="error">Não foi possível carregar as agendas.</Aviso>}
        {sessions.error && <Aviso tom="error">Não foi possível carregar os robôs recentes.</Aviso>}
      </div>

      <div className="flex items-center justify-between gap-3 md:mb-3">
        <div className="flex min-w-0 flex-wrap items-baseline gap-x-2.5">
          <h1 className="font-display text-[22px] font-extrabold tracking-[-0.015em]">Agenda</h1>
          <p className="text-[13px] text-mute max-md:sr-only">O Ouvira Notetaker entra nas suas reuniões do Meet e do Teams, grava e entrega a transcrição e o resumo.</p>
        </div>
        <div className="flex shrink-0 gap-2 md:hidden">
          <Button variant="secondary" onClick={acoes.enviar} className={TOQUE}><LinkIcon className="size-4" /> Enviar robô</Button>
          <Button variant="secondary" onClick={() => setAjustes(true)} aria-label="Ajustes da agenda" className="max-md:size-11 max-md:!px-0"><GearIcon className="size-[18px]" /></Button>
        </div>
      </div>

      <div className="mb-3.5 flex items-center gap-1.5 max-md:mt-2.5 md:gap-1">
        <Button variant="secondary" onClick={() => andar(-1)} aria-label={`${unidade} anterior`} className="!px-0 max-md:size-11 md:w-8"><ChevronLeftIcon className="size-4" /></Button>
        <Button variant="secondary" onClick={() => andar(1)} aria-label={`Próxim${modo === "mes" ? "o mês" : "a semana"}`} className="!px-0 max-md:size-11 md:w-8"><ChevronIcon className="size-4" /></Button>
        <h2 aria-live="polite" className="min-w-0 truncate text-[16px] font-semibold max-md:ml-1.5 max-md:flex-1 md:order-1 md:ml-4 md:text-[17px]">{titulo}</h2>
        <Button variant="secondary" onClick={() => irPara(somaDias(agora, 0))} className={cx(TOQUE, "md:ml-1")}>Hoje</Button>
        <div className="order-2 ml-auto hidden shrink-0 items-center gap-3 md:flex">
          <div role="group" aria-label="Ver por" className="grid h-8 w-36 grid-cols-2 rounded-md bg-neutral-soft p-[3px]">
            {(["mes", "semana"] as const).map((m) => (
              <button key={m} type="button" aria-pressed={modo === m} onClick={() => setModo(m)} className={cx("rounded text-[13px]", modo === m ? "border border-track bg-white font-semibold text-ink" : "font-medium text-ink-2 hover:text-ink")}>{m === "mes" ? "Mês" : "Semana"}</button>
            ))}
          </div>
          <Button variant="secondary" onClick={acoes.enviar}><LinkIcon className="size-4" /> Enviar robô</Button>
        </div>
      </div>

      {semAgenda && !cobre && <ConecteAgenda c={conexoes} className="mb-4 md:max-w-[440px]" />}
      <div className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_320px]">
        <div className="min-w-0">
          <div className="relative">
            <Calendario modo={modo} sel={sel} agora={agora} mapa={mapa} limite={limite} carregando={carregando} legenda={!semAgenda || !cobre} aberta={chaveAberta} serie={serieAberta} onDia={irPara} onAbrir={abrir} />
            {semAgenda && cobre && <ConecteAgenda c={conexoes} className={cx(sobreAGrade, "max-md:mt-3.5 md:top-[150px]")} />}
            {semProximas && (
              <div className={cx("rounded-xl border border-track bg-white px-6 py-5 max-md:mt-3.5", cobre ? cx(sobreAGrade, "md:top-[400px]") : "mt-3.5")}>
                <p className="text-[15px] font-semibold">Nenhuma reunião com link nos próximos dias</p>
                <p className="mt-1 text-[13px] leading-[1.5] text-ink-2">Quando houver uma reunião do Meet ou do Teams, ela aparece aqui e o robô entra sozinho, de acordo com a regra.</p>
              </div>
            )}
          </div>
          {(!semAgenda || !cobre) && <Legenda className="mt-2.5 px-1 md:hidden" />}
        </div>
        <section aria-labelledby={item && !celular ? "ag-voltar" : "ag-dia"} className={cx("relative min-w-0 md:rounded-lg md:border md:border-line md:bg-white", semAgenda && doDia.length === 0 && "max-md:hidden")}>
          <div className="h-full xl:absolute xl:inset-0 xl:overflow-y-auto">
            {detalhe && !celular ? (
              <>
                <button ref={voltar} id="ag-voltar" type="button" onClick={fechar} className="sticky top-0 z-20 flex h-[42px] w-full items-center gap-1.5 rounded-t-lg border-b border-line bg-white px-3 text-[12px] font-medium text-ink-2 hover:bg-bg focus-visible:-outline-offset-2">
                  <ChevronLeftIcon className="size-4" /> <span className="sr-only">Voltar para </span>{tituloDia(sel, agora)}
                </button>
                <div className="px-4 pt-3">{detalhe}</div>
              </>
            ) : <PainelDia dia={sel} hoje={agora} itens={doDia} vazio={vazio} acoes={acoes} onAbrir={(it) => abrir(it, sel)} />}
          </div>
        </section>
      </div>

      {/* ---- resumo das conexões, da regra e do e-mail do robô; no celular fica tudo nos ajustes */}
      <div className="mt-4 hidden min-h-[50px] flex-wrap items-center gap-x-4 gap-y-2 rounded-lg border border-line bg-white px-4 py-2.5 text-[12px] md:flex">
        <div className="flex items-center gap-2.5 font-medium">
          {ativas.length > 0 ? <CheckIcon className="size-4 text-ok" /> : anyConnected ? <AlertIcon className="size-4 text-warn" /> : <InfoIcon className="size-4 text-ink-2" />}
          {ativas.length > 0 ? `${lista.format(ativas.map((c) => c.label))} ${ativas.length > 1 ? "conectados" : "conectado"}` : anyConnected ? "Conexão expirada" : conns.data ? "Nenhuma agenda conectada" : conns.error ? "Agendas não carregadas" : "Carregando agendas…"}
          {anyConnected && <Button size="sm" variant="secondary" disabled={refreshing} onClick={() => void refresh()}>{refreshing && <Spinner />} Atualizar agora</Button>}
        </div>
        {settings.data && <p className="border-line leading-6 text-mute xl:border-l xl:pl-4">Entra sozinho: <span className="font-medium text-ink">{REGRAS.find((r) => r.id === current)!.curta}</span></p>}
        {settings.data?.inviteEmail && (
          <div className="flex items-center gap-2.5 border-line xl:border-l xl:pl-4 text-mute">
            <p>E-mail do robô: <span className="select-all font-medium text-ink">{settings.data.inviteEmail}</span></p>
            <Button size="sm" variant="secondary" onClick={() => void copyEmail(settings.data!.inviteEmail!)} aria-label="Copiar o e-mail do robô">Copiar</Button>
          </div>
        )}
        <Button size="sm" variant="secondary" onClick={() => setAjustes(true)} className="ml-auto"><GearIcon className="size-4" /> Ajustes da agenda</Button>
      </div>

      <Modal open={celular && !!item} onClose={fechar} title={tituloDia(sel, agora)} forma="janela">{detalhe}</Modal>
      <Ajustes aberta={ajustes} onFechar={() => setAjustes(false)} c={conexoes} regra={current} onRegra={(r) => void pickRule(r)} config={settings.data} onCopiar={(e) => void copyEmail(e)} />
      <EnviarRobo aberta={enviar} onFechar={() => setEnviar(false)} onEnviado={enviado} />
    </div>
  );
}
