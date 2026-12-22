import type { AdminFeedback, AdminInvite, AdminMetrics, AdminWaitlist, AdminWaitlistEntry } from "./types";

/** Modo demo: métricas de mentira, estáveis (sem aleatório), só para ver a tela. */
export function demoAdminMetrics(days: number): AdminMetrics {
  const today = new Date();
  const daily = Array.from({ length: days }, (_, i) => {
    const d = new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), today.getUTCDate() - (days - 1 - i)));
    const created = 2 + ((i * 5) % 7);
    const failed = i % 4 === 0 ? 1 : 0;
    return { date: d.toISOString().slice(0, 10), meetingsCreated: created, meetingsDone: created - failed, meetingsFailed: failed, newUsers: i % 3 === 0 ? 1 : 0 };
  });
  const sum = (k: "meetingsCreated" | "meetingsDone" | "meetingsFailed" | "newUsers") => daily.reduce((a, d) => a + d[k], 0);
  const done = sum("meetingsDone");
  const failed = sum("meetingsFailed");
  return {
    days,
    from: daily[0].date + "T00:00:00Z",
    to: new Date().toISOString(),
    users: { total: 24, newInWindow: sum("newUsers"), activeInWindow: Math.min(18, 3 + days) },
    meetings: {
      created: sum("meetingsCreated"),
      byStatus: { DONE: done, FAILED: failed },
      bySource: { upload: Math.round(done * 0.8), extension: done - Math.round(done * 0.8) + failed },
      failuresByErrorCode: failed ? { TRANSCRIPTION_FAILED: Math.ceil(failed / 2), AUDIO_INVALID: Math.floor(failed / 2) } : {},
      successRate: done + failed ? Math.round((done / (done + failed)) * 100) / 100 : null,
    },
    processing: { avgSeconds: 142, p50Seconds: 118, p95Seconds: 410, avgAudioMinutes: 23.4, queuedJobs: 1, oldestQueuedSeconds: 35 },
    usage: { audioMinutes: Math.round(done * 23.4), groqAudioSecondsToday: 5400, groqAudioDailyQuotaSeconds: 28800 },
    feedback: { count: 6, avgRating: 3.6, byContext: [{ context: "/app/reuniao/", count: 3, avgRating: 4.5 }, { context: "/app/agenda/", count: 2, avgRating: 2.5 }, { context: "extensao", count: 1, avgRating: null }] },
    waitlist: { total: 23, external: 19, lastExternalAt: new Date(Date.now() - 42 * 60_000).toISOString() },
    daily,
  };
}

/** Modo demo dos convites do beta: lista em memória, links de mentira. */
const DAY = 86400000;
export const demoAdminFeedback = (): AdminFeedback[] => [
  { id: 6, userEmail: "ana@exemplo.com", text: "O resumo acertou as decisões, mas trocou o nome de duas pessoas.", rating: 4, context: "/app/reuniao/", createdAt: iso(-0.1) },
  { id: 5, userEmail: "bruno@exemplo.com", text: null, rating: 2, context: "/app/agenda/", createdAt: iso(-0.4) },
  { id: 4, userEmail: "carla@exemplo.com", text: "A legenda <b>some</b> quando troco de aba.\nAconteceu duas vezes.", rating: null, context: "extensao 0.3.0 · meet", createdAt: iso(-1) },
  { id: 3, userEmail: "ana@exemplo.com", text: "Queria ver a semana inteira.", rating: 3, context: "/app/agenda/", createdAt: iso(-2) },
  { id: 2, userEmail: "bruno@exemplo.com", text: null, rating: 5, context: "/app/reuniao/", createdAt: iso(-3) },
  { id: 1, userEmail: "carla@exemplo.com", text: "Muito bom!", rating: null, context: "/app/reuniao/", createdAt: iso(-4) },
];
let demoInvitesList: AdminInvite[] | null = null;
let demoInviteSeq = 100;
const iso = (offsetDays: number) => new Date(Date.now() + offsetDays * DAY).toISOString();
function invitesList() {
  demoInvitesList ??= [
    { id: "3", email: "ana@exemplo.com", status: "PENDING", createdAt: iso(-2), expiresAt: iso(12), sentAt: null, usedAt: null, revokedAt: null, link: null },
    { id: "2", email: "bruno@exemplo.com", status: "USED", createdAt: iso(-6), expiresAt: iso(8), sentAt: iso(-6), usedAt: iso(-5), revokedAt: null, link: null },
    { id: "1", email: "carla@exemplo.com", status: "EXPIRED", createdAt: iso(-20), expiresAt: iso(-6), sentAt: iso(-20), usedAt: null, revokedAt: null, link: null },
  ];
  return demoInvitesList;
}
function make(email: string): AdminInvite {
  const id = String(++demoInviteSeq);
  return { id, email, status: "PENDING", createdAt: iso(0), expiresAt: iso(14), sentAt: null, usedAt: null, revokedAt: null, link: `https://ouvira.app/entrar?convite=DEMO-${id}-ABCD-2345` };
}
function patch(id: string, fn: (i: AdminInvite) => AdminInvite): AdminInvite {
  const list = invitesList();
  const idx = list.findIndex((i) => i.id === id);
  if (idx < 0) throw new Error("Convite não encontrado.");
  list[idx] = fn(list[idx]);
  return list[idx];
}
const DEMO_WAITLIST = ["marina.costa", "joao.pereira", "davi+teste", "carla.mendes", "rafael.lima", "bruna.alves", "tiago.rocha", "ana.souza"];
/** Lista de espera de exemplo: mais recentes primeiro, uma entrada da equipe. */
export function demoAdminWaitlist(limit: number, offset: number): AdminWaitlist {
  const status: AdminWaitlistEntry["inviteStatus"][] = [null, null, null, "PENDING", "USED", "EXPIRED", null, "USED"];
  const sources = ["linkedin", "direto", null, "x", "linkedin", "direto", "hero", null];
  const all: AdminWaitlistEntry[] = DEMO_WAITLIST.map((name, k) => ({
    id: DEMO_WAITLIST.length - k,
    email: `${name}@exemplo.com`,
    source: sources[k],
    utmMedium: sources[k] === "linkedin" ? "post" : null,
    utmCampaign: sources[k] === "linkedin" ? "beta-dez" : null,
    referrer: sources[k] === "linkedin" ? "linkedin.com" : null,
    createdAt: new Date(Date.now() - (k * 7 + 1) * 3600_000).toISOString(),
    confirmedAt: null,
    team: name.startsWith("davi"),
    inviteStatus: status[k],
    referrals: [2, 0, 0, 1, 0, 0, 3, 0][k] ?? 0,
  }));
  const counts = new Map<string, { total: number; confirmed: number }>();
  for (const e of all.filter((e) => !e.team)) {
    const key = e.source ?? "direto";
    const c = counts.get(key) ?? { total: 0, confirmed: 0 };
    c.total += 1;
    if (e.confirmedAt) c.confirmed += 1;
    counts.set(key, c);
  }
  const bySource = [...counts].map(([source, c]) => ({ source, ...c })).sort((a, b) => b.total - a.total || a.source.localeCompare(b.source));
  return { total: all.length, limit, offset, entries: all.slice(offset, offset + limit), bySource };
}

export const demoAdminInvites = {
  list: () => invitesList().map((i) => ({ ...i, link: null })),
  queue: () => Math.max(0, 12 - (demoInviteSeq % 12)),
  next(count: number): AdminInvite[] {
    const out = Array.from({ length: Math.min(count, 3) }, (_, k) => make(`espera${demoInviteSeq + k + 1}@exemplo.com`));
    invitesList().unshift(...out.map((i) => ({ ...i, link: null })).reverse());
    return out;
  },
  email(email: string): AdminInvite {
    const inv = make(email.trim().toLowerCase());
    invitesList().unshift({ ...inv, link: null });
    return inv;
  },
  resend: (id: string) => patch(id, (i) => ({ ...i, status: "PENDING", expiresAt: iso(14), link: `https://ouvira.app/entrar?convite=DEMO-${i.id}-NOVO-2345` })),
  revoke: (id: string) => ({ ...patch(id, (i) => ({ ...i, status: "REVOKED", revokedAt: iso(0), link: null })) }),
};
