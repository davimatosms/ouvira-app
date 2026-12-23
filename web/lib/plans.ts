import { EXTENSION_URL } from "./extension";
import type { BillingInterval, Plan, PlanCode } from "./types";

/**
 * Catálogo mostrado na landing e usado como base do demo. Os mesmos valores vêm de GET /api/plans
 * (a fonte da verdade é o `enum Plan` da API); aqui ficam porque a landing é estática e não chama a API.
 */
export const PLAN_CATALOG: Plan[] = [
  { code: "FREE", name: "Grátis", priceMonthlyCents: 0, priceAnnualCents: 0, minSeats: 1, monthlyMinutes: 300, audioRetentionDays: 7, audioReplay: false, entitlements: [] },
  { code: "PRO", name: "Pro", priceMonthlyCents: 3900, priceAnnualCents: 2900, minSeats: 1, monthlyMinutes: 1200, audioRetentionDays: 365, audioReplay: true, entitlements: ["AUDIO_REPLAY", "BOT", "LIVE_NOTES", "ASK_EMAIL", "INTEGRATIONS_FULL"] },
  { code: "EQUIPE", name: "Equipe", priceMonthlyCents: 5900, priceAnnualCents: 4500, minSeats: 3, monthlyMinutes: 2400, audioRetentionDays: 365, audioReplay: true, entitlements: ["AUDIO_REPLAY", "BOT", "LIVE_NOTES", "ASK_EMAIL", "INTEGRATIONS_FULL", "CRM", "WORKSPACE"] },
  { code: "EMPRESA", name: "Empresa", priceMonthlyCents: 8900, priceAnnualCents: 6900, minSeats: 10, monthlyMinutes: 6000, audioRetentionDays: 365, audioReplay: true, entitlements: ["AUDIO_REPLAY", "BOT", "LIVE_NOTES", "ASK_EMAIL", "INTEGRATIONS_FULL", "CRM", "WORKSPACE"] },
];

export const PLAN_ORDER: PlanCode[] = ["FREE", "PRO", "EQUIPE", "EMPRESA"];

/** "R$ 39" (sem centavos quando redondo). */
export function brl(cents: number): string {
  const v = cents / 100;
  return `R$ ${Number.isInteger(v) ? v : v.toFixed(2).replace(".", ",")}`;
}

/** Preço por usuário por mês no ciclo escolhido. */
export function priceOf(p: Plan, interval: BillingInterval): number {
  return interval === "anual" ? p.priceAnnualCents : p.priceMonthlyCents;
}

/** "1.200 min (20 h)". */
export function minutesLabel(minutes: number): string {
  const h = minutes / 60;
  return `${minutes.toLocaleString("pt-BR")} min (${Number.isInteger(h) ? h : h.toFixed(1).replace(".", ",")} h)`;
}

/** Retenção do áudio em texto: "7 dias" ou "1 ano". */
export function retentionLabel(days: number): string {
  return days >= 365 ? "1 ano" : `${days} dias`;
}

/** Limite do Grátis anunciado no site. Os 90 min por dia são o DAILY_MINUTES_PER_USER de produção. */
export const FREE_LIMIT_TEXT = `${PLAN_CATALOG[0].monthlyMinutes / 60} horas por mês, até 90 minutos por dia`;

/** Linhas de benefício de cada plano, em português, para a landing e para a página de planos. */
export const PLAN_FEATURES: Record<PlanCode, string[]> = {
  FREE: [FREE_LIMIT_TEXT, EXTENSION_URL ? "Extensão e envio de arquivo" : "Envio de arquivo (extensão em breve)", "Transcrição, resumo e tarefas", "Áudio guardado por 7 dias", "Perguntar sobre suas reuniões", "Link para compartilhar"],
  PRO: ["1.200 min por mês (20 h)", "Ouvir o áudio de novo, guardado por 1 ano", "Robô por agenda e link, notas ao vivo", "Perguntar também em e-mails encaminhados (em breve)", "Integrações completas, envio automático"],
  EQUIPE: ["Tudo do Pro, por licença", "2.400 min por mês por licença (40 h)", "Workspace com administração", "Perguntar nas reuniões do workspace", "Salesforce e HubSpot (em breve)", "Mínimo de 3 licenças"],
  EMPRESA: ["Tudo do Equipe, por licença", "6.000 min por mês por licença (100 h), uso justo", "Vários administradores", "Retenção do áudio configurável (em breve)", "Auditoria de envios (em breve)", "Mínimo de 10 licenças"],
};
