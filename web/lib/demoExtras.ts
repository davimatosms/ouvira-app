import type { CoachReport, CoachTrends, CoachWeek, CoachWeekly, ExportContent, ExportResult, Integration, IntegrationId, IntegrationTarget, McpInfo, McpToken, MeetingInsights, MeetingTeam, Preferences, Team, TeamInvite, TeamMember, TrainingConsent, Webhook, WebhookDelivery, WebhookEvent } from "./types";

/** Modo demo: estado em memória dos recursos de conta (preferências, integrações, equipes, coach). Mesmas formas da API. */
const delay = (ms = 250) => new Promise((r) => setTimeout(r, ms));
const iso = (daysAgo: number) => new Date(Date.now() - daysAgo * 86400000).toISOString();

// ---- preferências e aceite de treino (valem na sessão do navegador)
const PREFS_KEY = "ouvira.demo.prefs";
const CONSENT_KEY = "ouvira.demo.consent";
const CURRENT_VERSION = "2026-12-04";
function read<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    if (raw) return { ...fallback, ...JSON.parse(raw) } as T;
  } catch {}
  return fallback;
}
function write(key: string, v: unknown) {
  try {
    window.localStorage.setItem(key, JSON.stringify(v));
  } catch {}
}

// ---- integrações: Notion conectado, Trello disponível, Slack ainda sem chaves (available: false)
let integrations: Integration[] = [
  { tipo: "notion", name: "Notion", available: true, connected: true, account: "Workspace Ouvira", connectedAt: iso(12) },
  { tipo: "trello", name: "Trello", available: true, connected: false, account: null, connectedAt: null },
  { tipo: "slack", name: "Slack", available: false, connected: false, account: null, connectedAt: null },
];
const TARGETS: Record<IntegrationId, IntegrationTarget[]> = {
  notion: [{ id: "n1", name: "Tarefas do time", detail: null }, { id: "n2", name: "Atas de reunião", detail: null }],
  trello: [{ id: "t1", name: "A fazer", detail: "Quadro Produto" }, { id: "t2", name: "Em andamento", detail: "Quadro Produto" }],
  slack: [{ id: "s1", name: "#produto", detail: null }],
};

// ---- webhooks e MCP (demo: em memória)
let webhookList: Webhook[] = [
  { id: "w1", url: "https://hooks.zapier.com/hooks/catch/123456/abcdef/", events: ["meeting.ready", "tasks.created"], active: true, failureCount: 0, disabledReason: null, createdAt: iso(6) },
];
let deliveryList: WebhookDelivery[] = [
  { id: "d2", event: "tasks.created", status: "SUCCESS", attempts: 1, statusCode: 200, error: null, createdAt: iso(1), nextTryAt: null, deliveredAt: iso(1) },
  { id: "d1", event: "meeting.ready", status: "SUCCESS", attempts: 1, statusCode: 200, error: null, createdAt: iso(1), nextTryAt: null, deliveredAt: iso(1) },
];
let mcpTokens: McpToken[] = [{ id: "m1", name: "Claude", prefix: "ouv_a1B2", createdAt: iso(3), lastUsedAt: iso(0) }];
let demoSeq = 10;
const randomToken = () => "ouv_" + Array.from({ length: 43 }, () => "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"[Math.floor(Math.random() * 62)]).join("");

// ---- equipes e convites
let teams: Team[] = [
  { id: "1", name: "Produto", role: "dono", memberCount: 3, createdAt: iso(40) },
  { id: "2", name: "Operações", role: "membro", memberCount: 5, createdAt: iso(25) },
];
let invites: TeamInvite[] = [{ id: "10", teamId: "3", teamName: "Comercial", email: "davi@exemplo.com", status: "pendente", invitedByName: "Paula Marlin", createdAt: iso(1) }];
const members: Record<string, TeamMember[]> = {
  "1": [
    { userId: "1", name: "Davi Matos", email: "davi@exemplo.com", role: "dono", joinedAt: iso(40) },
    { userId: "2", name: "Ana Souza", email: "ana@exemplo.com", role: "membro", joinedAt: iso(30) },
    { userId: "3", name: "Bruna Reis", email: "bruna@exemplo.com", role: "membro", joinedAt: iso(20) },
  ],
};
const sharedWith: Record<string, MeetingTeam[]> = { "planejamento-x": [{ teamId: "1", teamName: "Produto", sharedAt: iso(4) }] };
let teamCounter = 10;

// ---- coach (calculado só da transcrição; no demo, valores fixos para a reunião de exemplo)
const COACH: CoachReport = {
  meetingId: "planejamento-x",
  durationSec: 72 * 60,
  speakers: [
    { label: "SPEAKER_01", name: "Davi Matos", color: "#0F766E", talkSeconds: 1740, talkPercent: 40, words: 3620, wordsPerMinute: 124.8, fillers: [{ term: "né", count: 14 }, { term: "então", count: 9 }, { term: "tipo", count: 4 }], fillerTotal: 27, fillersPerMinute: 0.9, longestMonologueSec: 212, interruptionsMade: 2, interruptionsReceived: 5 },
    { label: "SPEAKER_02", name: "SPEAKER_02", color: "#86198F", talkSeconds: 1520, talkPercent: 35, words: 3380, wordsPerMinute: 133.4, fillers: [{ term: "assim", count: 11 }, { term: "né", count: 8 }], fillerTotal: 19, fillersPerMinute: 0.7, longestMonologueSec: 168, interruptionsMade: 6, interruptionsReceived: 3 },
    { label: "SPEAKER_03", name: "Carlos Lima", color: "#A16207", talkSeconds: 1090, talkPercent: 25, words: 2150, wordsPerMinute: 118.4, fillers: [{ term: "tipo", count: 7 }], fillerTotal: 7, fillersPerMinute: 0.4, longestMonologueSec: 96, interruptionsMade: 1, interruptionsReceived: 1 },
  ],
};
const TRENDS: CoachTrends = {
  basis: "voce",
  note: "Calculado com as reuniões em que você aparece como Davi Matos.",
  meetingsConsidered: 6,
  meetingsIdentified: 4,
  averages: { wordsPerMinute: 121.6, fillersPerMinute: 1.1, longestMonologueSec: 180, interruptionsMade: 2.3, interruptionsReceived: 3.8 },
  topFillers: [{ term: "né", count: 46 }, { term: "então", count: 31 }, { term: "tipo", count: 12 }],
  meetings: [
    { meetingId: "planejamento-x", title: "Planejamento do Projeto X", createdAt: iso(5), identified: true, speakerName: "Davi Matos", wordsPerMinute: 124.8, fillersPerMinute: 0.9, longestMonologueSec: 212, interruptionsMade: 2, interruptionsReceived: 5 },
    { meetingId: "cliente-marlin", title: "Reunião com cliente · Marlin", createdAt: iso(1), identified: true, speakerName: "Davi Matos", wordsPerMinute: 118.2, fillersPerMinute: 1.4, longestMonologueSec: 150, interruptionsMade: 3, interruptionsReceived: 2 },
  ],
};

// ---- sentimento e engajamento (estimativas fixas para a reunião de exemplo)
const INSIGHTS: MeetingInsights = {
  meetingId: "planejamento-x",
  detailed: true,
  tone: { label: "positivo", score: 0.35, reason: "Alinhamento tranquilo, com uma preocupação com o prazo." },
  topics: [
    { title: "Escopo", label: "positivo", score: 0.5 },
    { title: "Prazo de entrega", label: "negativo", score: -0.4 },
    { title: "Orçamento", label: "neutro", score: 0.05 },
  ],
  engagement: { score: 74, level: "alto", reasons: ["3 pessoas falaram", "Fala bem distribuída", "5 perguntas na reunião"] },
  speakers: [
    { label: "SPEAKER_01", name: "Davi Matos", color: "#0F766E", sentiment: { label: "positivo", score: 0.6, reason: "Animado com o escopo fechado." }, engagement: { score: 82, questions: 3, turns: 41, acknowledgments: 6, avgResponseSec: 1.4, talkPercent: 40, reasons: ["Participação equilibrada (40% da fala)", "Fez 3 perguntas", "Respondeu em 1,4 s, em média"] } },
    { label: "SPEAKER_02", name: "SPEAKER_02", color: "#86198F", sentiment: { label: "negativo", score: -0.35, reason: "Preocupada com o prazo apertado." }, engagement: { score: 71, questions: 2, turns: 33, acknowledgments: 2, avgResponseSec: 2.1, talkPercent: 35, reasons: ["Participação equilibrada (35% da fala)", "Fez 2 perguntas", "Interrompeu 6 vezes"] } },
    { label: "SPEAKER_03", name: "Carlos Lima", color: "#A16207", sentiment: { label: "neutro", score: 0.1, reason: "Falou de forma objetiva, sem emoção marcada." }, engagement: { score: 58, questions: 0, turns: 18, acknowledgments: 5, avgResponseSec: 3.6, talkPercent: 25, reasons: ["Falou pouco (25% da fala)", "Não fez perguntas", "5 respostas curtas de concordância"] } },
  ],
  note: "Estimativas a partir do que foi dito, sem vídeo. Ironia e o silêncio de quem só ouve não aparecem.",
};
const WEEKLY_BASE: Omit<CoachWeek, "weekStart">[] = [
  { meetings: 3, identified: 3, wordsPerMinute: 138, fillersPerMinute: 1.9, longestMonologueSec: 240, interruptionsMade: 3.3, engagement: 61, sentiment: 0.1 },
  { meetings: 4, identified: 3, wordsPerMinute: 134, fillersPerMinute: 1.7, longestMonologueSec: 225, interruptionsMade: 3, engagement: 63, sentiment: 0.15 },
  { meetings: 0, identified: 0, wordsPerMinute: null, fillersPerMinute: null, longestMonologueSec: null, interruptionsMade: null, engagement: null, sentiment: null },
  { meetings: 2, identified: 2, wordsPerMinute: 131, fillersPerMinute: 1.5, longestMonologueSec: 205, interruptionsMade: 2.5, engagement: 66, sentiment: 0.2 },
  { meetings: 5, identified: 4, wordsPerMinute: 128, fillersPerMinute: 1.4, longestMonologueSec: 198, interruptionsMade: 2.6, engagement: 69, sentiment: 0.1 },
  { meetings: 3, identified: 3, wordsPerMinute: 126, fillersPerMinute: 1.2, longestMonologueSec: 190, interruptionsMade: 2.1, engagement: 71, sentiment: 0.3 },
  { meetings: 4, identified: 4, wordsPerMinute: 124, fillersPerMinute: 1.1, longestMonologueSec: 184, interruptionsMade: 2.3, engagement: 73, sentiment: 0.25 },
  { meetings: 2, identified: 1, wordsPerMinute: 122, fillersPerMinute: 0.9, longestMonologueSec: 176, interruptionsMade: 1.8, engagement: 74, sentiment: 0.35 },
];
function weekly(weeks: number): CoachWeekly {
  const monday = new Date();
  monday.setHours(0, 0, 0, 0);
  monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7));
  const series: CoachWeek[] = [];
  for (let i = weeks - 1; i >= 0; i--) {
    const d = new Date(monday);
    d.setDate(d.getDate() - i * 7);
    const base = i < WEEKLY_BASE.length ? WEEKLY_BASE[WEEKLY_BASE.length - 1 - i] : null;
    const empty = { meetings: 0, identified: 0, wordsPerMinute: null, fillersPerMinute: null, longestMonologueSec: null, interruptionsMade: null, engagement: null, sentiment: null };
    series.push({ weekStart: d.toISOString().slice(0, 10), ...(base ?? empty) });
  }
  const total = series.reduce((a, w) => a + w.meetings, 0);
  const ident = series.reduce((a, w) => a + w.identified, 0);
  return { weeks, note: `Você foi identificado em ${ident} de ${total} reuniões; nas outras, vale a média de todos. Renomeie seu falante com o seu nome para ver só os seus números.`, series };
}

export const demoExtras = {
  async getPreferences(): Promise<Preferences> {
    await delay(150);
    return read<Preferences>(PREFS_KEY, { notifyEmail: true, recapEmail: false, weeklyEmail: false });
  },
  async setPreferences(p: Partial<Preferences>): Promise<Preferences> {
    const next = { ...read<Preferences>(PREFS_KEY, { notifyEmail: true, recapEmail: false, weeklyEmail: false }), ...p };
    write(PREFS_KEY, next);
    return next;
  },
  async getConsent(): Promise<TrainingConsent> {
    await delay(150);
    return { ...read<TrainingConsent>(CONSENT_KEY, { accepted: false, acceptedAt: null, version: null, currentVersion: CURRENT_VERSION }), currentVersion: CURRENT_VERSION };
  },
  async setConsent(accepted: boolean): Promise<TrainingConsent> {
    const next: TrainingConsent = accepted ? { accepted: true, acceptedAt: new Date().toISOString(), version: CURRENT_VERSION, currentVersion: CURRENT_VERSION } : { accepted: false, acceptedAt: null, version: null, currentVersion: CURRENT_VERSION };
    write(CONSENT_KEY, next);
    return next;
  },

  async webhooks(): Promise<Webhook[]> {
    await delay(200);
    return structuredClone(webhookList);
  },
  async createWebhook(url: string, events: WebhookEvent[]): Promise<Webhook> {
    await delay(300);
    if (!url.startsWith("https://")) throw new Error("A URL precisa começar com https://.");
    const w: Webhook = { id: `w${++demoSeq}`, url, events, active: true, failureCount: 0, disabledReason: null, createdAt: new Date().toISOString() };
    webhookList = [...webhookList, w];
    return { ...w, secret: "whsec_" + randomToken().slice(4, 36) };
  },
  async updateWebhook(id: string, p: { url?: string; events?: WebhookEvent[]; active?: boolean }): Promise<Webhook> {
    await delay(200);
    webhookList = webhookList.map((w) => (w.id === id ? { ...w, ...(p.url ? { url: p.url } : {}), ...(p.events ? { events: p.events } : {}), ...(p.active === undefined ? {} : { active: p.active, failureCount: 0, disabledReason: p.active ? null : "Desativado por você." }) } : w));
    return structuredClone(webhookList.find((w) => w.id === id)!);
  },
  async deleteWebhook(id: string): Promise<void> {
    await delay(200);
    webhookList = webhookList.filter((w) => w.id !== id);
  },
  async testWebhook(id: string): Promise<void> {
    await delay(300);
    deliveryList = [{ id: `d${++demoSeq}`, event: "webhook.test", status: "SUCCESS", attempts: 1, statusCode: 200, error: null, createdAt: new Date().toISOString(), nextTryAt: null, deliveredAt: new Date().toISOString() }, ...deliveryList];
    void id;
  },
  async deliveries(id: string): Promise<WebhookDelivery[]> {
    await delay(200);
    void id;
    return structuredClone(deliveryList);
  },
  async mcpInfo(): Promise<McpInfo> {
    await delay(200);
    return { serverUrl: "https://api.ouvira.app/mcp", tokens: structuredClone(mcpTokens) };
  },
  async createMcpToken(name: string): Promise<McpToken> {
    await delay(300);
    const token = randomToken();
    const t: McpToken = { id: `m${++demoSeq}`, name, prefix: token.slice(0, 8), createdAt: new Date().toISOString(), lastUsedAt: null };
    mcpTokens = [t, ...mcpTokens];
    return { ...t, token };
  },
  async revokeMcpToken(id: string): Promise<void> {
    await delay(200);
    mcpTokens = mcpTokens.filter((t) => t.id !== id);
  },

  async integrations(): Promise<Integration[]> {
    await delay(200);
    return structuredClone(integrations);
  },
  /** Demo: "conectar" não sai do app; marca como conectado. */
  async connect(tipo: IntegrationId): Promise<Integration[]> {
    await delay(500);
    integrations = integrations.map((i) => (i.tipo === tipo ? { ...i, connected: true, account: tipo === "trello" ? "Quadro Produto" : "Workspace Ouvira", connectedAt: new Date().toISOString() } : i));
    return structuredClone(integrations);
  },
  async disconnect(tipo: IntegrationId): Promise<void> {
    await delay(200);
    integrations = integrations.map((i) => (i.tipo === tipo ? { ...i, connected: false, account: null, connectedAt: null } : i));
  },
  async targets(tipo: IntegrationId): Promise<IntegrationTarget[]> {
    await delay(300);
    return structuredClone(TARGETS[tipo]);
  },
  async export(tipo: IntegrationId, conteudo: ExportContent, tasksOpen: number): Promise<ExportResult> {
    await delay(700);
    return { tipo, conteudo, created: conteudo === "tarefas" ? tasksOpen : 1, url: tipo === "slack" ? null : "https://example.com/demo" };
  },

  async teams(): Promise<Team[]> {
    await delay(200);
    return structuredClone(teams);
  },
  async createTeam(name: string): Promise<Team> {
    await delay(300);
    const t: Team = { id: String(++teamCounter), name, role: "dono", memberCount: 1, createdAt: new Date().toISOString() };
    teams = [...teams, t];
    return t;
  },
  async deleteTeam(id: string): Promise<void> {
    await delay(200);
    teams = teams.filter((t) => t.id !== id);
  },
  async members(id: string): Promise<TeamMember[]> {
    await delay(200);
    return structuredClone(members[id] ?? [{ userId: "1", name: "Davi Matos", email: "davi@exemplo.com", role: "dono", joinedAt: iso(10) }]);
  },
  async leaveTeam(id: string): Promise<void> {
    await delay(200);
    teams = teams.filter((t) => t.id !== id);
  },
  async inviteToTeam(): Promise<void> {
    await delay(400);
  },
  async myInvites(): Promise<TeamInvite[]> {
    await delay(200);
    return structuredClone(invites);
  },
  async acceptInvite(id: string): Promise<Team> {
    await delay(300);
    const inv = invites.find((i) => i.id === id);
    invites = invites.filter((i) => i.id !== id);
    const t: Team = { id: inv?.teamId ?? "3", name: inv?.teamName ?? "Equipe", role: "membro", memberCount: 4, createdAt: iso(60) };
    teams = [...teams, t];
    return t;
  },
  async declineInvite(id: string): Promise<void> {
    await delay(200);
    invites = invites.filter((i) => i.id !== id);
  },
  async meetingTeams(meetingId: string): Promise<MeetingTeam[]> {
    await delay(150);
    return structuredClone(sharedWith[meetingId] ?? []);
  },
  async shareWithTeam(meetingId: string, teamId: string): Promise<MeetingTeam> {
    await delay(250);
    const t = teams.find((x) => x.id === teamId);
    const item: MeetingTeam = { teamId, teamName: t?.name ?? "Equipe", sharedAt: new Date().toISOString() };
    sharedWith[meetingId] = [...(sharedWith[meetingId] ?? []).filter((x) => x.teamId !== teamId), item];
    return item;
  },
  async unshareWithTeam(meetingId: string, teamId: string): Promise<void> {
    await delay(200);
    sharedWith[meetingId] = (sharedWith[meetingId] ?? []).filter((x) => x.teamId !== teamId);
  },

  async coach(meetingId: string): Promise<CoachReport> {
    await delay(300);
    return { ...structuredClone(COACH), meetingId };
  },
  async insights(meetingId: string): Promise<MeetingInsights> {
    await delay(300);
    return { ...structuredClone(INSIGHTS), meetingId };
  },
  async coachWeekly(weeks: number): Promise<CoachWeekly> {
    await delay(300);
    return weekly(weeks);
  },
  async coachTrends(): Promise<CoachTrends> {
    await delay(300);
    return structuredClone(TRENDS);
  },
};

/** Gera um WAV mudo para o player do demo (sem áudio real). 8 kHz, 8 bits, no máximo 5 minutos. */
export function demoAudioBlob(durationSec: number): Blob {
  const rate = 8000;
  const n = Math.max(1, Math.min(durationSec, 300)) * rate;
  const buf = new ArrayBuffer(44 + n);
  const v = new DataView(buf);
  const str = (o: number, t: string) => [...t].forEach((c, i) => v.setUint8(o + i, c.charCodeAt(0)));
  str(0, "RIFF");
  v.setUint32(4, 36 + n, true);
  str(8, "WAVEfmt ");
  v.setUint32(16, 16, true);
  v.setUint16(20, 1, true);
  v.setUint16(22, 1, true);
  v.setUint32(24, rate, true);
  v.setUint32(28, rate, true);
  v.setUint16(32, 1, true);
  v.setUint16(34, 8, true);
  str(36, "data");
  v.setUint32(40, n, true);
  new Uint8Array(buf, 44).fill(128);
  return new Blob([buf], { type: "audio/wav" });
}
