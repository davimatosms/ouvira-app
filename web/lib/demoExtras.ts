import type { AutoJoinRule, BotSession, BotSettings, BotStatus, CalendarConnection, CalendarEvent, CalendarId, CoachReport, CoachTrends, ExportContent, ExportResult, Integration, IntegrationId, IntegrationTarget, MeetingTeam, Preferences, Team, TeamInvite, TeamMember, TrainingConsent } from "./types";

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

// ---- agenda e robô (demo): Google conectado com cinco reuniões, uma delas gravando agora
const isoAt = (daysAgo: number, h: number, m: number) => {
  const d = new Date(Date.now() - daysAgo * 86400000);
  d.setHours(h, m, 0, 0);
  return d.toISOString();
};
const minutes = (m: number) => new Date(Date.now() + m * 60000).toISOString();
let calendars: CalendarConnection[] = [
  { tipo: "google", label: "Google Calendar", available: true, connected: true, accountEmail: "voce@empresa.com.br", lastSyncedAt: iso(0), needsReconnect: false },
  { tipo: "outlook", label: "Outlook", available: true, connected: false, accountEmail: null, lastSyncedAt: null, needsReconnect: false },
];
let botRule: AutoJoinRule = "TODAS";
type DemoEvent = CalendarEvent;
const ev = (id: string, title: string, start: number, len: number, platform: CalendarEvent["platform"], organizerSelf: boolean, externalGuests: boolean, attendeeCount: number): DemoEvent => ({
  id, provider: "google", title, startsAt: minutes(start), endsAt: minutes(start + len), platform,
  platformLabel: { MEET: "Google Meet", TEAMS: "Microsoft Teams", ZOOM: "Zoom" }[platform], meetingUrl: platform === "ZOOM" ? "https://us02web.zoom.us/j/81234567890" : platform === "TEAMS" ? "https://teams.microsoft.com/l/meetup-join/demo" : "https://meet.google.com/abc-defg-hij",
  organizerSelf, externalGuests, attendeeCount, autoJoin: null, willJoin: false, supported: platform !== "ZOOM",
  sessionId: null, botStatus: null, botDetail: null, meetingId: null,
});
let agenda: DemoEvent[] = [
  ev("e1", "Revisão semanal do time", -12, 40, "MEET", false, false, 6),
  ev("e2", "Daily · Time de Produto", 8, 15, "MEET", true, false, 4),
  ev("e3", "Reunião com cliente · Marlin", 120, 60, "TEAMS", false, true, 3),
  ev("e4", "Planejamento do trimestre", 26 * 60, 60, "MEET", true, false, 5),
  ev("e5", "Workshop de produto", 30 * 60, 60, "ZOOM", true, true, 8),
];
const WILL = (e: CalendarEvent, rule: AutoJoinRule) => e.supported && (e.autoJoin ?? (rule === "TODAS" || (rule === "ORGANIZO" && e.organizerSelf) || (rule === "EXTERNOS" && e.externalGuests)));
/** Estado do robô de cada evento: o que entra em até 15 min já está agendado; o que começou há pouco está gravando. */
function refreshAgenda() {
  agenda = agenda.map((e) => {
    const will = WILL(e, botRule);
    const start = new Date(e.startsAt).getTime() - Date.now();
    const status: BotStatus | null = !will ? null : start <= 0 ? "GRAVANDO" : start <= 15 * 60000 ? "AGENDADO" : null;
    return { ...e, willJoin: will, botStatus: status, sessionId: status ? `s-${e.id}` : null, botDetail: null };
  });
}
type DemoSession = BotSession & { _t0?: number };
let demoSessions: DemoSession[] = [
  { id: "h1", platform: "MEET", platformLabel: "Google Meet", title: "Daily · Time de Produto", startsAt: isoAt(0, 9, 30), status: "CONCLUIDO", detail: null, meetingId: "daily-produto", manual: false, sharedWithOther: false, joinedAt: isoAt(0, 9, 29), leftAt: isoAt(0, 9, 50), timeline: [] },
  { id: "h2", platform: "TEAMS", platformLabel: "Microsoft Teams", title: "Reunião com cliente · Marlin", startsAt: isoAt(1, 16, 0), status: "CONCLUIDO", detail: null, meetingId: "cliente-marlin", manual: false, sharedWithOther: false, joinedAt: isoAt(1, 15, 59), leftAt: isoAt(1, 16, 52), timeline: [] },
  { id: "h3", platform: "MEET", platformLabel: "Google Meet", title: "Alinhamento com fornecedor", startsAt: isoAt(2, 11, 0), status: "NAO_ADMITIDO", detail: "Ninguém admitiu o Ouvira Notetaker a tempo. Peça ao anfitrião para admitir o robô ou use a extensão nesta reunião.", meetingId: null, manual: true, sharedWithOther: false, joinedAt: null, leftAt: isoAt(2, 11, 10), timeline: [] },
];
/** Robô enviado agora: AGENDADO → ENTRANDO → SALA_DE_ESPERA → GRAVANDO conforme o tempo passa. */
function liveStatus(s: DemoSession): DemoSession {
  if (!s._t0 || ["CANCELADO"].includes(s.status)) return s;
  const t = (Date.now() - s._t0) / 1000;
  const status: BotStatus = t < 3 ? "AGENDADO" : t < 7 ? "ENTRANDO" : t < 12 ? "SALA_DE_ESPERA" : "GRAVANDO";
  return { ...s, status };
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

  // ---- agenda e robô
  async calendarConnections(): Promise<CalendarConnection[]> {
    await delay(200);
    return structuredClone(calendars);
  },
  async connectCalendar(tipo: CalendarId): Promise<void> {
    await delay(500);
    calendars = calendars.map((c) => (c.tipo === tipo ? { ...c, connected: true, accountEmail: tipo === "outlook" ? "voce@empresa.com.br" : c.accountEmail, lastSyncedAt: new Date().toISOString() } : c));
  },
  async disconnectCalendar(tipo: CalendarId): Promise<void> {
    await delay(200);
    calendars = calendars.map((c) => (c.tipo === tipo ? { ...c, connected: false, accountEmail: null, lastSyncedAt: null } : c));
  },
  async calendarEvents(): Promise<CalendarEvent[]> {
    await delay(250);
    refreshAgenda();
    return structuredClone(agenda.filter((e) => new Date(e.endsAt).getTime() > Date.now() && calendars.some((c) => c.connected && c.tipo === e.provider)));
  },
  async setEventAutoJoin(eventId: string, autoJoin: boolean | null): Promise<CalendarEvent> {
    await delay(200);
    agenda = agenda.map((e) => (e.id === eventId ? { ...e, autoJoin } : e));
    refreshAgenda();
    return structuredClone(agenda.find((e) => e.id === eventId)!);
  },
  async botSettings(): Promise<BotSettings> {
    await delay(150);
    return { rule: botRule, botName: "Ouvira Notetaker", maxConcurrent: 2 };
  },
  async saveBotRule(rule: AutoJoinRule): Promise<BotSettings> {
    await delay(200);
    botRule = rule;
    refreshAgenda();
    return { rule, botName: "Ouvira Notetaker", maxConcurrent: 2 };
  },
  async joinBot(meetingUrl: string): Promise<BotSession> {
    await delay(400);
    const url = meetingUrl.trim();
    const platform = /meet\.google\.com\/[a-z]{3}-[a-z]{4}-[a-z]{3}/i.test(url) ? "MEET" : /teams\.(microsoft|live)\.com/i.test(url) ? "TEAMS" : null;
    if (/zoom\.us\//i.test(url)) throw new Error("O robô do Ouvira ainda não entra em reuniões do Zoom. Use a extensão do Chrome para gravar esta reunião.");
    if (!platform) throw new Error("Cole um link de reunião do Google Meet ou do Microsoft Teams.");
    const s: DemoSession = { id: `m${Date.now()}`, platform, platformLabel: platform === "MEET" ? "Google Meet" : "Microsoft Teams", title: `Reunião no ${platform === "MEET" ? "Google Meet" : "Microsoft Teams"}`, startsAt: new Date().toISOString(), status: "AGENDADO", detail: null, meetingId: null, manual: true, sharedWithOther: false, joinedAt: null, leftAt: null, timeline: [], _t0: Date.now() };
    demoSessions = [s, ...demoSessions];
    return liveStatus(s);
  },
  async botSessions(): Promise<BotSession[]> {
    await delay(200);
    return structuredClone(demoSessions.map(liveStatus).map(({ _t0, ...s }) => (void _t0, s)));
  },
  async cancelBotSession(sessionId: string): Promise<BotSession> {
    await delay(200);
    demoSessions = demoSessions.map((s) => (s.id === sessionId ? { ...s, _t0: undefined, status: "CANCELADO", detail: "Você tirou o robô desta reunião." } : s));
    const { _t0, ...found } = demoSessions.find((s) => s.id === sessionId)!;
    void _t0;
    return structuredClone(found);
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
