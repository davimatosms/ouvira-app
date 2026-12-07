import { PLAN_CATALOG } from "./plans";
import type { BillingInterval, CheckoutInput, PlanCode, Subscription } from "./types";

/**
 * Modo demo: o plano da pessoa fica no navegador (nada é cobrado). Começa no Grátis, para dar para ver o player
 * travado; "assinar" na página de planos ativa o plano na hora, como o gateway de demonstração da API.
 */
const KEY = "ouvira.demo.plan";
type Saved = { plan: PlanCode; interval: BillingInterval; seats: number; teamId: string | null; cancelAtPeriodEnd: boolean };
const FREE: Saved = { plan: "FREE", interval: "mensal", seats: 1, teamId: null, cancelAtPeriodEnd: false };

function read(): Saved {
  try {
    const raw = window.localStorage.getItem(KEY);
    if (raw) return { ...FREE, ...(JSON.parse(raw) as Partial<Saved>) };
  } catch {}
  return FREE;
}
function write(s: Saved) {
  try {
    window.localStorage.setItem(KEY, JSON.stringify(s));
  } catch {}
}

/** O plano atual permite ouvir o áudio de novo? */
export function demoPlaybackAllowed(): boolean {
  if (typeof window === "undefined") return false;
  return PLAN_CATALOG.find((p) => p.code === read().plan)?.audioReplay ?? false;
}

export function demoSubscription(): Subscription {
  const s = read();
  const plan = PLAN_CATALOG.find((p) => p.code === s.plan) ?? PLAN_CATALOG[0];
  const paid = plan.code !== "FREE";
  const end = new Date(Date.now() + (s.interval === "anual" ? 365 : 30) * 86400000).toISOString();
  return {
    plan: plan.code, planName: plan.name, source: paid ? (plan.code === "PRO" ? "PESSOAL" : "EQUIPE") : null,
    teamId: paid && plan.code !== "PRO" ? s.teamId : null, interval: paid ? s.interval : null, status: paid ? "ativa" : null,
    seats: s.seats, seatsUsed: plan.code === "PRO" || !paid ? 1 : Math.min(s.seats, 3), currentPeriodEnd: paid ? end : null,
    cancelAtPeriodEnd: paid && s.cancelAtPeriodEnd, canManage: paid, monthlyMinutes: plan.monthlyMinutes, minutesUsed: 128,
    audioRetentionDays: plan.audioRetentionDays, audioReplay: plan.audioReplay, entitlements: plan.entitlements,
    audioNotice: null, provider: paid ? "demo" : null,
  };
}

export function demoCheckout(input: CheckoutInput): void {
  const plan = PLAN_CATALOG.find((p) => p.code === input.plan);
  write({ plan: input.plan, interval: input.interval, seats: input.seats ?? plan?.minSeats ?? 1, teamId: input.teamId ?? null, cancelAtPeriodEnd: false });
}

/** No demo o "portal" cancela no fim do ciclo e volta ao Grátis na hora seguinte (simples de ver). */
export function demoPortal(): void {
  const s = read();
  write(s.plan === "FREE" ? s : FREE);
}
