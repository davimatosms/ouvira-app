import type { BotSession, BotStatus, CalendarConnection, CalendarEvent } from "./types";

/**
 * Agenda em calendário: dias da grade e o que cai em cada um. Puro, sem imports de código, para os testes do Node.
 * Tudo no fuso do navegador; andar de dia em dia usa o construtor de Date, que acerta virada de mês e horário de verão.
 */

/** Aparência da reunião na grade. A forma do ícone muda junto com a cor. */
export type Tipo = "entra" | "nao" | "zoom" | "espera" | "processando" | "vaga" | "gravando" | "pronta" | "erro";

const TIPO_DO_STATUS: Record<BotStatus, Tipo> = {
  AGENDADO: "entra", ENTRANDO: "espera", SALA_DE_ESPERA: "espera", GRAVANDO: "gravando", PROCESSANDO: "processando", CONCLUIDO: "pronta",
  NAO_ADMITIDO: "erro", REMOVIDO: "nao", OPT_OUT: "nao", CANCELADO: "nao", LIMITE: "vaga", ERRO: "erro",
};
/** Status em que ainda dá para tirar o robô (a API recusa os outros). */
const ABERTOS: BotStatus[] = ["AGENDADO", "ENTRANDO", "SALA_DE_ESPERA", "GRAVANDO"];

/** Uma reunião da tela: evento da agenda, sessão do robô (dias passados e "Enviar robô") ou os dois. */
export type Item = {
  chave: string; titulo: string; plataforma: string; inicio: Date; fim: Date | null;
  /** Quando o robô saiu: a API não devolve o fim marcado de reunião passada; serve só para a altura na semana. */
  saida: Date | null;
  tipo: Tipo; status: BotStatus | null; detalhe: string | null; meetingId: string | null;
  /** Sessão que ainda dá para cancelar em "Tirar o robô". */
  sessaoAberta: string | null;
  enviadoPorVoce: boolean; evento: CalendarEvent | null;
};

const dois = (n: number) => String(n).padStart(2, "0");
export const chaveDia = (d: Date) => `${d.getFullYear()}-${dois(d.getMonth() + 1)}-${dois(d.getDate())}`;
export const somaDias = (d: Date, n: number) => new Date(d.getFullYear(), d.getMonth(), d.getDate() + n);
export const hora = (d: Date) => `${dois(d.getHours())}:${dois(d.getMinutes())}`;

/** Semana de domingo a sábado em que o dia cai. */
export const semanaDe = (d: Date): Date[] => Array.from({ length: 7 }, (_, i) => somaDias(d, i - d.getDay()));

/** Semanas que cobrem o mês do dia: 4, 5 ou 6. */
export function semanasDoMes(d: Date): Date[][] {
  const primeiro = new Date(d.getFullYear(), d.getMonth(), 1);
  const dias = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();
  const n = Math.ceil((primeiro.getDay() + dias) / 7);
  return Array.from({ length: n }, (_, i) => semanaDe(somaDias(primeiro, i * 7)));
}

/** Muda de mês: cai em hoje, se for o mês de hoje, ou no dia 1º. */
export function mudaMes(d: Date, n: number, hoje: Date): Date {
  const alvo = new Date(d.getFullYear(), d.getMonth() + n, 1);
  return alvo.getFullYear() === hoje.getFullYear() && alvo.getMonth() === hoje.getMonth() ? somaDias(hoje, 0) : alvo;
}

function doEvento(ev: CalendarEvent, sessao: BotSession | undefined): Item {
  const status = ev.botStatus ?? sessao?.status ?? null;
  return {
    chave: `ev-${ev.id}`, titulo: ev.title || "Reunião sem título", plataforma: ev.platformLabel, inicio: new Date(ev.startsAt), fim: new Date(ev.endsAt), saida: null,
    tipo: status ? TIPO_DO_STATUS[status] : !ev.supported ? "zoom" : ev.willJoin ? "entra" : "nao",
    status, detalhe: ev.botDetail ?? sessao?.detail ?? null, meetingId: ev.meetingId ?? sessao?.meetingId ?? null,
    sessaoAberta: ev.sessionId && ev.botStatus && ABERTOS.includes(ev.botStatus) ? ev.sessionId : null,
    enviadoPorVoce: !!sessao?.manual, evento: ev,
  };
}

function daSessao(s: BotSession): Item {
  return {
    chave: `s-${s.id}`, titulo: s.title || "Reunião", plataforma: s.platformLabel, inicio: new Date(s.startsAt), fim: null, saida: s.leftAt ? new Date(s.leftAt) : null,
    tipo: TIPO_DO_STATUS[s.status], status: s.status, detalhe: s.detail, meetingId: s.meetingId,
    sessaoAberta: ABERTOS.includes(s.status) ? s.id : null, enviadoPorVoce: s.manual, evento: null,
  };
}

const mesmaReuniao = (titulo: string, inicio: string) => `${new Date(inicio).getTime()}|${titulo}`;

/**
 * Junta as próximas reuniões (`/api/calendar/events`) com os robôs recentes (`/api/bot/sessions`) sem repetir. A API
 * desliga do evento a sessão cancelada: ela só volta para a reunião pelo título e horário, e nunca cobre um robô ativo.
 */
export function juntarReunioes(eventos: CalendarEvent[], sessoes: BotSession[]): Item[] {
  const porId = new Map(sessoes.map((s) => [s.id, s]));
  const canceladas = new Map<string, BotSession>();
  const comRobo = new Set<string>();
  for (const s of sessoes) {
    const k = mesmaReuniao(s.title, s.startsAt);
    if (s.status !== "CANCELADO") comRobo.add(k);
    else if (!canceladas.has(k)) canceladas.set(k, s);
  }
  const usadas = new Set<string>();
  const itens = eventos.map((ev) => {
    const k = mesmaReuniao(ev.title, ev.startsAt);
    if (ev.sessionId) usadas.add(ev.sessionId);
    const cancelada = canceladas.get(k);
    if (cancelada) canceladas.delete(k);
    const sessao = ev.sessionId ? porId.get(ev.sessionId) : !ev.willJoin ? cancelada : undefined;
    return doEvento(ev, sessao);
  });
  for (const s of sessoes) {
    if (usadas.has(s.id)) continue;
    const k = mesmaReuniao(s.title, s.startsAt);
    if (s.status === "CANCELADO" && (comRobo.has(k) || canceladas.get(k) !== s)) continue;
    itens.push(daSessao(s));
  }
  return itens.sort((a, b) => a.inicio.getTime() - b.inicio.getTime() || a.titulo.localeCompare(b.titulo));
}

/** Itens por dia. Reunião que passa da meia-noite aparece em cada dia que ocupa; a que termina às 00:00 fica só no dia em que começou. */
export function porDia(itens: Item[]): Map<string, Item[]> {
  const dias = new Map<string, Item[]>();
  for (const it of itens) {
    const ultimo = it.fim && it.fim > it.inicio ? new Date(it.fim.getTime() - 1) : it.inicio;
    for (let d = somaDias(it.inicio, 0); d <= ultimo; d = somaDias(d, 1)) {
      const k = chaveDia(d);
      const lista = dias.get(k);
      if (lista) lista.push(it);
      else dias.set(k, [it]);
    }
  }
  return dias;
}

/** Até onde todas as agendas conectadas foram lidas; null quando a API ainda não sabe. */
export function lidaAte(conexoes: CalendarConnection[]): Date | null {
  const datas = conexoes.filter((c) => c.connected && !c.needsReconnect).map((c) => c.syncedUntil ?? null);
  if (datas.length === 0 || datas.includes(null)) return null;
  return new Date(Math.min(...datas.map((d) => new Date(d!).getTime())));
}

export type Bloco = { item: Item; topo: number; altura: number; coluna: number; colunas: number };

/** Posição das reuniões de um dia na semana, em horas desde a meia-noite, com as que se sobrepõem lado a lado. */
export function blocosDoDia(dia: Date, itens: Item[], minimo = 0.65): Bloco[] {
  const inicioDia = somaDias(dia, 0);
  const fimDia = somaDias(dia, 1);
  const h = (d: Date) => (d <= inicioDia ? 0 : d >= fimDia ? 24 : d.getHours() + d.getMinutes() / 60);
  const blocos: Bloco[] = itens.map((item) => {
    const a = Math.min(h(item.inicio), 24 - minimo);
    const fim = item.fim ?? item.saida;
    return { item, topo: a, altura: Math.max(minimo, (fim ? h(fim) : a) - a), coluna: 0, colunas: 1 };
  }).sort((a, b) => a.topo - b.topo || b.altura - a.altura);
  let grupo: Bloco[] = [];
  let fim = 0;
  const fecha = () => {
    const n = Math.max(0, ...grupo.map((b) => b.coluna + 1));
    for (const b of grupo) b.colunas = n;
    grupo = [];
  };
  for (const b of blocos) {
    if (grupo.length && b.topo >= fim - 1e-6) fecha();
    if (!grupo.length) fim = 0;
    const livres = new Set(grupo.filter((g) => g.topo + g.altura > b.topo + 1e-6).map((g) => g.coluna));
    while (livres.has(b.coluna)) b.coluna++;
    grupo.push(b);
    fim = Math.max(fim, b.topo + b.altura);
  }
  fecha();
  return blocos;
}

/** Horas da grade da semana: 8h às 19h, ou mais, se houver reunião fora disso. */
export function horasDaSemana(blocos: Bloco[]): [number, number] {
  return [Math.min(8, ...blocos.map((b) => Math.floor(b.topo))), Math.max(19, ...blocos.map((b) => Math.min(24, Math.ceil(b.topo + b.altura))))];
}
