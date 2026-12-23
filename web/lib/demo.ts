import { demoPlaybackAllowed } from "./demoPlan";
import type { Answer, AskHistoryItem, Meeting, MeetingSource, MeetingSummary, MeetingType, Me, PublicShare, ShareInfo, Segment, Speaker, Task, User } from "./types";

/** Modo demo: dados simulados em memória (mesmas formas do contrato da API). */
export const DEMO_CODE = "123456";
export const PROCESS_MS = 24000;
export const STEPS = ["Enviado", "Transcrevendo", "Separando falantes", "Resumindo"] as const;

const iso = (daysAgo: number, h: number, m: number) => {
  const d = new Date();
  d.setDate(d.getDate() - daysAgo);
  d.setHours(h, m, 0, 0);
  return d.toISOString();
};

const sp = (...names: string[]): Speaker[] => names.map((name, i) => ({ label: `SPEAKER_0${i + 1}`, name, color: i }));
const seg = (speaker: string, startSec: number, text: string): Segment => ({ speaker, startSec, endSec: startSec + 20, text });

type Row = Meeting & { source?: MeetingSource; startedAt?: number; processMs?: number; failed?: boolean; share?: ShareInfo | null; teamIds?: string[]; ownerName?: string };

const planejamentoSegs: Segment[] = [
  seg("SPEAKER_01", 12, "Bom dia, pessoal. Vamos revisar o prazo do Projeto X. Hoje a entrega está marcada para 12 de dezembro."),
  seg("SPEAKER_02", 47, "Eu acho difícil. A integração com o sistema do cliente ainda depende da homologação, que só sai na semana que vem."),
  seg("SPEAKER_03", 82, "Se a homologação atrasar, a gente empurra para 26 de dezembro e congela o escopo até o dia 5, para não acumular mudança em cima de uma base que ainda pode mexer."),
  seg("SPEAKER_01", 2580, "Fechado. Então a decisão é mover a entrega para 26 de dezembro. Você confirma com o cliente?"),
  seg("SPEAKER_02", 2615, "Confirmo ainda hoje. Mando o e-mail até o fim da tarde e aviso vocês. Também vou perguntar se a homologação pode ser antecipada para quinta-feira."),
  seg("SPEAKER_03", 4128, "Ótimo. Eu atualizo o backlog e travo as histórias novas hoje mesmo. Se der, adianto a parte de relatórios, que não depende do cliente."),
  seg("SPEAKER_01", 4190, "Só um aviso: na sexta eu estou fora, então qualquer dúvida sobre a homologação fala com o Carlos."),
];

const mk = (
  id: string, title: string, type: MeetingType, durationSec: number, createdAt: string, speakers: Speaker[],
  segments: Segment[], summary: string, decisions: string[], tasks: [string, string | null, string | null, boolean, number][],
  extra: Partial<Row> = {},
): Row => ({
  id, title, type, status: "DONE", durationSec, createdAt, speakers, segments, summary, decisions,
  mine: true, audioAvailable: false, playbackAllowed: false, topics: [], openQuestions: [], speakerStats: [],
  tasks: tasks.map(([text, owner, due, done, startSec], i) => ({ id: `${id}-t${i + 1}`, meetingId: id, meetingTitle: title, text, owner, due, done, startSec })),
  ...extra,
});

const rows: Row[] = [
  mk("alinhamento-semanal", "Alinhamento semanal · Operações", "geral", 41 * 60, iso(0, 11, 15), [], [], "", [], [],
    { status: "PROCESSING", startedAt: Date.now(), processMs: 12 * 60 * 1000, step: 1, progress: 0 }),
  mk("revisao-orcamento", "Revisão do orçamento 2027", "geral", 63 * 60, iso(0, 10, 40), [], [], "", [], [],
    { status: "QUEUED", queuePosition: 1, etaText: "amanhã cedo, quando a cota da Groq renovar" }),
  mk("daily-produto", "Daily · Time de Produto", "daily", 18 * 60, iso(0, 9, 30), sp("Davi Matos", "Ana Souza", "Carlos Lima", "Bruna Reis"),
    [seg("SPEAKER_01", 5, "Bom dia, vamos de rodada rápida. Ana, como está o checkout novo?"), seg("SPEAKER_02", 22, "Terminei o fluxo do Pix ontem. Falta só o teste com o banco sandbox."), seg("SPEAKER_03", 61, "Eu estou travado na migração do banco, preciso de uma revisão até amanhã."), seg("SPEAKER_04", 98, "Posso revisar hoje à tarde. Depois pego os ajustes de acessibilidade.")],
    "A equipe fez a rodada diária. O checkout com Pix está quase pronto, a migração do banco precisa de revisão e os ajustes de acessibilidade entram na sequência.\n- Checkout com Pix falta só o teste no sandbox\n- Migração do banco aguarda revisão da Bruna",
    ["Bruna revisa a migração do banco ainda hoje."],
    [["Testar Pix no banco sandbox", "Ana Souza", "Hoje", false, 22], ["Revisar a migração do banco", "Bruna Reis", "Hoje", false, 98]],
    { audioAvailable: true, audioExpiresAt: iso(-365, 9, 30), source: "bot_meet" }),
  mk("cliente-marlin", "Reunião com cliente · Marlin", "cliente", 52 * 60, iso(1, 16, 0), sp("Davi Matos", "Paula Marlin", "Carlos Lima"),
    [seg("SPEAKER_01", 8, "Obrigado por reservar o horário. A ideia é alinhar a data de entrega e o ambiente de testes."), seg("SPEAKER_02", 1328, "Vamos pedir a homologação do ambiente até quinta-feira. Do nosso lado, a data de 26 de dezembro está confirmada."), seg("SPEAKER_03", 1400, "Perfeito. Preciso só do acesso ao ambiente de testes para fechar os cenários.")],
    "Reunião de alinhamento com a Marlin. O cliente confirmou a data de 26 de dezembro e vai liberar o ambiente de testes.\n- Homologação do ambiente pedida até quinta-feira\n- Acesso ao ambiente de testes pendente",
    ["Data de entrega de 26 de dezembro confirmada pelo cliente."],
    [["Responder dúvidas da homologação", "Davi Matos", "Esta semana", false, 1328], ["Pedir acesso ao ambiente de testes", "Carlos Lima", null, false, 1400]],
    { source: "bot_teams" }),
  mk("planejamento-x", "Planejamento do Projeto X", "geral", 72 * 60, iso(5, 14, 30), sp("Davi Matos", "Falante 2", "Carlos Lima"), planejamentoSegs,
    "A equipe revisou o cronograma do Projeto X e concluiu que a homologação do cliente coloca em risco a entrega de 12 de dezembro. O grupo decidiu adiar a entrega para 26 de dezembro e congelar o escopo.\n- Homologação do cliente prevista para a próxima semana\n- Escopo congelado a partir de 5 de dezembro",
    ["Entrega do Projeto X movida de 12 para 26 de dezembro.", "Escopo congelado a partir de 5 de dezembro."],
    [["Confirmar nova data com o cliente", "SPEAKER_02", "Amanhã", false, 2615], ["Enviar ata para o time", "Davi Matos", "Amanhã", false, 2580], ["Congelar escopo no backlog", "Carlos Lima", "5 dez", false, 4128], ["Revisar plano de testes", "Davi Matos", "10 dez", true, 4190]],
    { teamIds: ["1"], ownerName: "Davi Matos", audioAvailable: true, audioExpiresAt: iso(-365, 14, 30), topics: [{ title: "Prazo da entrega", startSec: 12, endSec: 82 }, { title: "Homologação do cliente", startSec: 47, endSec: 2580 }, { title: "Decisão e responsáveis", startSec: 2580, endSec: 4190 }],
      openQuestions: ["A homologação pode ser antecipada para quinta-feira?", "Quem cobre o Carlos na sexta?"],
      speakerStats: [{ label: "SPEAKER_01", seconds: 1740, percent: 40, turns: 14 }, { label: "SPEAKER_02", seconds: 1520, percent: 35, turns: 11 }, { label: "SPEAKER_03", seconds: 1090, percent: 25, turns: 9 }] }),
  mk("um-a-um-maria", "1:1 com a Maria", "1:1", 34 * 60, iso(9, 11, 0), sp("Davi Matos", "Maria Alves"),
    [seg("SPEAKER_01", 4, "Como você está se sentindo com a carga de trabalho dessa sprint?"), seg("SPEAKER_02", 30, "Bem, mas gostaria de pegar mais coisas de arquitetura no próximo ciclo.")],
    "Conversa de acompanhamento. A Maria está confortável com a carga atual e pediu mais demandas de arquitetura no próximo ciclo.",
    ["Incluir a Maria nas decisões de arquitetura do próximo ciclo."],
    [["Marcar sessão de arquitetura com a Maria", "Davi Matos", "Próxima semana", false, 30]]),
  mk("entrevista-backend", "Entrevista · Dev Backend", "entrevista", 48 * 60, iso(10, 10, 0), sp("Davi Matos", "Rafael Torres"),
    [seg("SPEAKER_01", 10, "Conte um pouco sobre o último sistema que você projetou."), seg("SPEAKER_02", 41 * 60 + 15, "Eu usaria uma fila no Postgres antes de pensar em um broker separado.")],
    "Entrevista técnica para a vaga de backend. O candidato demonstrou boa base em modelagem e filas, com pontos a aprofundar em observabilidade.",
    [], [["Preparar roteiro da próxima entrevista", "Davi Matos", "4 dez", false, 2475]]),
  mk("trimestre-produto", "Planejamento do trimestre · Produto", "geral", 55 * 60, iso(3, 15, 0), sp("Ana Souza", "Davi Matos", "Bruna Reis"),
    [seg("SPEAKER_01", 9, "Vamos fechar as três apostas do trimestre e quem lidera cada uma."), seg("SPEAKER_02", 70, "Eu pego o checkout e o Pix; a Bruna fica com a migração do banco."), seg("SPEAKER_03", 130, "Fechado. Preciso de duas semanas sem interrupção para a migração.")],
    "A equipe de Produto definiu as três apostas do trimestre: checkout com Pix, migração do banco e acessibilidade. Cada uma tem uma pessoa responsável.\n- Checkout com Pix liderado pelo Davi\n- Migração do banco liderada pela Bruna",
    ["Três apostas do trimestre aprovadas."], [["Detalhar o plano da migração do banco", "Bruna Reis", "Próxima semana", false, 130]],
    { mine: false, ownerName: "Ana Souza", teamIds: ["1"], speakerStats: [{ label: "SPEAKER_01", seconds: 1500, percent: 45, turns: 12 }, { label: "SPEAKER_02", seconds: 1000, percent: 30, turns: 8 }, { label: "SPEAKER_03", seconds: 830, percent: 25, turns: 6 }] }),
  mk("ops-semanal", "Operações · Semanal", "geral", 38 * 60, iso(6, 10, 0), sp("Carlos Lima", "Paula Marlin"),
    [seg("SPEAKER_01", 6, "Resumo da semana: o atendimento fechou dentro da meta."), seg("SPEAKER_02", 55, "Só ficou pendente o contrato do fornecedor de nuvem.")],
    "Revisão semanal de Operações. Atendimento dentro da meta; o contrato do fornecedor de nuvem segue pendente.",
    [], [["Cobrar o contrato do fornecedor de nuvem", "Paula Marlin", "Sexta", false, 55]],
    { mine: false, ownerName: "Carlos Lima", teamIds: ["2"] }),
  mk("retro-12", "Retro da sprint 12", "geral", 65 * 60, iso(11, 15, 0), sp("Davi Matos", "Ana Souza", "Carlos Lima", "Bruna Reis", "Paula"),
    [], "", [], [], { status: "FAILED", failed: true, errorCode: "DIARIZATION_FAILED" }),
  mk("treinamento-vendas", "Treinamento de vendas · Turma 3", "aula", 2 * 3600 + 25 * 60, iso(12, 9, 0), [], [], "", [], [],
    { status: "FAILED", failed: true, errorCode: "AUDIO_TOO_LONG" }),
  mk("call-fornecedor", "Call com fornecedor · Nuvem", "cliente", 27 * 60, iso(13, 17, 30), [], [], "", [], [],
    { status: "FAILED", failed: true, errorCode: "QUOTA_EXCEEDED" }),
];

/** Demo: `/app/reuniao/?id=falha-<CODIGO>` mostra a tela de falha de qualquer errorCode (inclusive um desconhecido, que vira INTERNAL). */
function demoFailure(id: string): Row | null {
  const code = /^falha-(.+)$/.exec(id)?.[1];
  if (!code) return null;
  return mk(id, `Exemplo de falha · ${code}`, "geral", 48 * 60, iso(0, 14, 41), [], [], "", [], [], { status: "FAILED", failed: true, errorCode: code.toUpperCase() });
}

let db: Row[] = rows;
let counter = 100;
const delay = (ms = 350) => new Promise((r) => setTimeout(r, ms));

export const demoUser: User = { id: "u-demo", name: "Davi Matos", email: "davi@exemplo.com", avatarUrl: null };
let usageMinutes = 200;

export function demoUserFor(email: string | null): User {
  return email ? { ...demoUser, name: null, email } : demoUser;
}

function view(r: Row, now = Date.now()): Row {
  if (r.status === "PROCESSING" && r.startedAt) {
    const p = Math.min(1, (now - r.startedAt) / (r.processMs ?? PROCESS_MS));
    if (p >= 1) {
      r.status = "DONE";
      r.speakers = sp("Você", "SPEAKER_02");
      r.segments = [seg("SPEAKER_01", 6, "Vamos começar. Primeiro ponto: o que ficou pendente da semana passada?"), seg("SPEAKER_02", 40, "Faltou fechar o orçamento e confirmar o prazo com o fornecedor.")];
      r.summary = "Reunião enviada por você, transcrita e resumida em modo demo.\n- Orçamento ainda precisa ser fechado\n- Prazo com o fornecedor a confirmar";
      r.decisions = ["Fechar o orçamento até sexta-feira."];
      r.tasks = [{ id: `${r.id}-t1`, meetingId: r.id, meetingTitle: r.title, text: "Confirmar prazo com o fornecedor", owner: "Você", due: "Sexta", done: false, startSec: 40 }];
      delete r.startedAt;
      delete r.processMs;
    } else {
      r.progress = p;
      r.step = Math.min(3, Math.floor(p * 4) + 1);
    }
  }
  r.playbackAllowed = r.audioAvailable && demoPlaybackAllowed();
  return r;
}

/**
 * Convites do demo (o servidor confere no login): qualquer código de 16 letras/números vale,
 * menos os que têm EXPIRA (expirado), USADO (já usado) ou OUTRO (enviado para outro e-mail).
 * Sem convite, e-mails que começam com "novo" ou "espera" recebem INVITE_REQUIRED.
 */
export function demoInviteCheck(code: string | undefined, email: string | null): string | null {
  if (!code) return email && /^(novo|espera)/i.test(email.trim()) ? "INVITE_REQUIRED" : null;
  const c = code.toUpperCase().replace(/[\s-]/g, "");
  if (c.length !== 16 || /[^A-Z0-9]/.test(c)) return "INVITE_INVALID";
  if (c.includes("EXPIRA")) return "INVITE_EXPIRED";
  if (c.includes("USADO")) return "INVITE_ALREADY_USED";
  if (c.includes("OUTRO")) return "INVITE_EMAIL_MISMATCH";
  return null;
}

export const demo = {
  async me(user: User): Promise<Me> {
    return { ...user, usage: { minutesUsed: usageMinutes, minutesLimit: 600, minutesToday: 38, dailyLimit: 120 } };
  },
  async list(q = "", status = "", scope = "minhas"): Promise<MeetingSummary[]> {
    await delay(250);
    const term = q.trim().toLowerCase();
    const teamId = scope.startsWith("equipe:") ? scope.slice(7) : null;
    return db
      .filter((r) => (teamId ? r.teamIds?.includes(teamId) : r.mine))
      .map((r) => view(r))
      .filter((r) => !status || r.status === status)
      .map((r) => {
        if (!term) return { r, snippet: undefined };
        const hay = [r.title, r.summary, ...r.decisions, ...r.tasks.map((t) => t.text), ...r.segments.map((s) => s.text)];
        const hit = hay.find((h) => h.toLowerCase().includes(term));
        return { r, snippet: hit && hit !== r.title ? hit : undefined, ok: !!hit };
      })
      .filter((x) => !term || ("ok" in x && x.ok))
      .sort((a, b) => b.r.createdAt.localeCompare(a.r.createdAt))
      .map(({ r, snippet }) => ({
        id: r.id, title: r.title, type: r.type, durationSec: r.durationSec, createdAt: r.createdAt, status: r.status,
        speakers: r.speakers.length || 2, snippet, step: r.step, progress: r.progress, source: r.source ?? "upload",
        ...(teamId ? { mine: r.mine, ownerName: r.mine ? "Você" : r.ownerName } : {}),
      }));
  },
  async get(id: string): Promise<Meeting | null> {
    await delay(200);
    let r = db.find((x) => x.id === id);
    if (!r) {
      const f = demoFailure(id);
      if (f) db = [...db, (r = f)];
    }
    if (!r) return null;
    const v = structuredClone(view(r));
    if (!v.speakerStats.length && v.segments.length) {
      const secs: Record<string, { s: number; n: number }> = {};
      for (const g of v.segments) (secs[g.speaker] ??= { s: 0, n: 0 }, secs[g.speaker].s += g.endSec - g.startSec, secs[g.speaker].n++);
      const tot = Object.values(secs).reduce((a, x) => a + x.s, 0) || 1;
      v.speakerStats = Object.entries(secs).map(([label, x]) => ({ label, seconds: x.s, percent: Math.round((x.s / tot) * 1000) / 10, turns: x.n }));
    }
    return v;
  },
  async create(file: File, title: string, type: MeetingType, durationSec: number): Promise<{ id: string }> {
    await delay(900);
    const id = `up-${++counter}`;
    const t = title.trim() || file.name.replace(/\.[^.]+$/, "");
    const d = durationSec || 20 * 60;
    db = [{ id, mine: true, audioAvailable: false, playbackAllowed: false, topics: [], openQuestions: [], speakerStats: [], title: t, type, status: "PROCESSING", durationSec: d, createdAt: new Date().toISOString(), speakers: [], segments: [], summary: "", decisions: [], tasks: [], startedAt: Date.now(), step: 1, progress: 0 }, ...db];
    usageMinutes += Math.round(d / 60);
    return { id };
  },
  async patch(id: string, p: { title?: string; summary?: string; speakers?: Speaker[] }): Promise<Meeting | null> {
    await delay(200);
    const r = db.find((x) => x.id === id);
    if (!r) return null;
    if (p.title !== undefined) r.title = p.title;
    if (p.summary !== undefined) r.summary = p.summary;
    // Como a API: só os falantes enviados mudam; nome vazio volta ao "Falante N".
    if (p.speakers) {
      r.speakers = r.speakers.map((s, i) => {
        const novo = p.speakers?.find((x) => x.label === s.label);
        return novo ? { ...s, name: novo.name || `Falante ${i + 1}` } : s;
      });
    }
    return structuredClone(r);
  },
  async deleteAudio(id: string) {
    await delay(200);
    const r = db.find((x) => x.id === id);
    if (r) {
      r.audioAvailable = false;
      delete r.audioExpiresAt;
    }
  },
  async remove(id: string) {
    await delay(200);
    db = db.filter((x) => x.id !== id);
  },
  async reprocess(id: string) {
    await delay(300);
    const r = db.find((x) => x.id === id);
    if (r) {
      r.status = "PROCESSING";
      r.startedAt = Date.now();
      delete r.processMs;
      r.failed = false;
      r.progress = 0;
      r.step = 1;
      r.segments = planejamentoSegs.slice(0, 4);
      r.speakers = sp("Você", "SPEAKER_02", "SPEAKER_03");
      r.summary = "Retrospectiva da sprint 12: a equipe destacou que a homologação atrasou duas vezes e travou o deploy.\n- Atraso na homologação travou o deploy\n- Melhorar a comunicação com o cliente";
      r.decisions = ["Pedir homologação com uma semana de antecedência nas próximas sprints."];
      r.tasks = [];
    }
  },
  async share(id: string, include: boolean, days: number | null): Promise<ShareInfo> {
    await delay(300);
    // Token de demonstração: guarda o id da reunião e se inclui transcrição, para a página /c/ abrir em outra aba.
    const token = `demo-${id}-${include ? "t" : "s"}-${Math.random().toString(36).slice(2, 8)}`;
    const origin = typeof window === "undefined" ? "https://ouvira.app" : window.location.origin;
    const info = { url: `${origin}/c/#${token}`, includeTranscript: include, expiresAt: days ? new Date(Date.now() + days * 86400000).toISOString() : null };
    const r = db.find((x) => x.id === id);
    if (r) r.share = info;
    return info;
  },
  async shareInfo(id: string): Promise<ShareInfo | null> {
    return db.find((x) => x.id === id)?.share ?? null;
  },
  async unshare(id: string) {
    await delay(200);
    const r = db.find((x) => x.id === id);
    if (r) r.share = null;
  },
  /**
   * Página pública no modo demo. Exemplos fixos de cada estado (ver DEMO_SHARE_TOKENS);
   * tokens gerados pelo ShareModal (`demo-<id>-t|s-xxxx`) abrem a reunião de exemplo.
   * Devolve o `code` de erro do contrato em vez de lançar, para não depender de ApiError aqui.
   */
  async publicShare(token: string): Promise<PublicShare | { code: "SHARE_EXPIRED" | "SHARE_NOT_FOUND" | "SHARE_RATE_LIMITED" } | "loading"> {
    await delay(500);
    if (token === "demo-expirado") return { code: "SHARE_EXPIRED" };
    if (token === "demo-limite") return { code: "SHARE_RATE_LIMITED" };
    if (token === "demo-carregando") return "loading";
    const m = token.match(/^demo-(.+)-([ts])(?:-[a-z0-9]+)?$/);
    const id = token === "demo" || token === "demo-sem" ? "planejamento-x" : m?.[1];
    const include = token === "demo" ? true : token === "demo-sem" ? false : m?.[2] === "t";
    const r = id ? db.find((x) => x.id === id) : undefined;
    if (!r || view(r).status !== "DONE") return { code: "SHARE_NOT_FOUND" };
    const v = view(r);
    return structuredClone({
      title: v.title, type: v.type, createdAt: v.createdAt, durationSec: v.durationSec, speakers: v.speakers, summary: v.summary, decisions: v.decisions,
      tasks: v.tasks.map((t) => ({ text: t.text, owner: t.owner, due: t.due, done: t.done, startSec: t.startSec })),
      includeTranscript: include, segments: include ? v.segments : null, expiresAt: new Date(Date.now() + 7 * 86400000).toISOString(),
    });
  },
  async tasks(done?: boolean, scope = "minhas"): Promise<Task[]> {
    await delay(250);
    const teamId = scope.startsWith("equipe:") ? scope.slice(7) : null;
    const all = db.filter((r) => (teamId ? r.teamIds?.includes(teamId) : r.mine)).map((r) => view(r)).flatMap((r) => r.tasks);
    return structuredClone(done === undefined ? all : all.filter((t) => t.done === done));
  },
  async setTask(id: string, done: boolean): Promise<Task | null> {
    for (const r of db) {
      const t = r.tasks.find((x) => x.id === id);
      if (t) {
        t.done = done;
        return { ...t };
      }
    }
    return null;
  },
  async addTask(meetingId: string, text: string): Promise<Task | null> {
    const r = db.find((x) => x.id === meetingId);
    if (!r) return null;
    const t: Task = { id: `${meetingId}-t${++counter}`, meetingId, meetingTitle: r.title, text, owner: null, due: null, done: false, startSec: 0 };
    r.tasks.push(t);
    return { ...t };
  },
  async ask(question: string): Promise<Answer> {
    await delay(2200);
    const a = demoAnswer(question);
    askLog.unshift({ id: `p${++counter}`, question: question.trim(), createdAt: new Date().toISOString(), ...a });
    return a;
  },
  async askHistory(limit = 20): Promise<AskHistoryItem[]> {
    if (askLog.length === 0) seedAskLog();
    return askLog.slice(0, limit).map((x) => ({ ...x }));
  },
  async deleteAskHistory(id: string): Promise<void> {
    const i = askLog.findIndex((x) => x.id === id);
    if (i >= 0) askLog.splice(i, 1);
    askSeeded = true;
  },
  count: () => db.length,
};

const askLog: AskHistoryItem[] = [];
let askSeeded = false;
/** Duas perguntas de exemplo, só na primeira vez (apagar tudo não traz de volta). */
function seedAskLog() {
  if (askSeeded) return;
  askSeeded = true;
  const ago = (h: number) => new Date(Date.now() - h * 3600_000).toISOString();
  askLog.push({ id: "p-exemplo-1", question: "Quais tarefas estão com o Carlos?", createdAt: ago(3), ...demoAnswer("tarefa") },
    { id: "p-exemplo-2", question: "O que ficou decidido sobre o prazo do Projeto X?", createdAt: ago(27), ...demoAnswer("prazo") });
}

function demoAnswer(question: string): Answer {
  {
    const q = question.toLowerCase();
    const c = (id: string, startSec: number, quote: string) => {
      const r = db.find((x) => x.id === id)!;
      return { meetingId: id, meetingTitle: r.title, startSec, quote };
    };
    if (/carlos|tarefa/.test(q))
      return { answer: "O Carlos tem duas tarefas abertas: congelar o escopo no backlog (até 5 de dezembro) e pedir acesso ao ambiente de testes, combinada na reunião com o cliente.", citations: [c("planejamento-x", 4128, "Eu atualizo o backlog e travo as histórias novas hoje mesmo."), c("cliente-marlin", 1400, "Preciso só do acesso ao ambiente de testes para fechar os cenários.")] };
    if (/orçamento|orcamento/.test(q))
      return { answer: "O orçamento apareceu no 1:1 e nas reuniões enviadas por você, mas ainda não há valores fechados. A conversa mais recente diz que ele precisa ser fechado até sexta-feira.", citations: [c("daily-produto", 61, "Eu estou travado na migração do banco, preciso de uma revisão até amanhã.")] };
    if (/cliente/.test(q))
      return { answer: "Na última reunião com o cliente (Marlin), a data de entrega de 26 de dezembro foi confirmada e ficou combinado pedir a homologação do ambiente até quinta-feira.", citations: [c("cliente-marlin", 1328, "Vamos pedir a homologação do ambiente até quinta-feira.")] };
    return { answer: "O prazo de entrega do Projeto X foi adiado de 12 para 26 de dezembro. No planejamento do dia 24, o grupo decidiu congelar o escopo a partir de 5 de dezembro para absorver o atraso na homologação. Na reunião com o cliente, a data de 26 de dezembro foi confirmada.", citations: [c("planejamento-x", 2580, "Fechado. Então a decisão é mover a entrega para 26 de dezembro."), c("cliente-marlin", 1328, "A data de 26 de dezembro está confirmada."), c("retro-12", 0, "A homologação atrasou duas vezes e travou o deploy.")] };
  }
}
