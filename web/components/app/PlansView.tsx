"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState } from "react";
import { cx } from "@/components/ui/primitives";
import { ApiError, IS_DEMO, api } from "@/lib/api";
import { PLAN_FEATURES, PLAN_ORDER, brl, minutesLabel, priceOf, retentionLabel } from "@/lib/plans";
import type { BillingInterval, Plan, Subscription, Team } from "@/lib/types";
import { useLoad } from "@/lib/useLoad";
import { useApp } from "./AppProvider";
import { CheckIcon, LockIcon } from "./icons";
import { Button, Card, Chips, Notice, PageHeader, ProgressBar, Skeleton, Spinner, buttonClass, inputClass } from "./ui";

const dateText = (iso: string) => new Date(iso).toLocaleDateString("pt-BR", { day: "numeric", month: "long", year: "numeric" });

/** Abre o endereço devolvido pela API: externo (Stripe) sai do app; interno (demo) só recarrega os dados. */
function go(url: string, reload: () => void) {
  if (/^https?:\/\//i.test(url)) window.location.assign(url);
  else reload();
}

/** Página de planos: o plano atual, a escolha de ciclo e os botões de assinar (Stripe) e de gerenciar (portal). */
export function PlansView() {
  const { toast } = useApp();
  const params = useSearchParams();
  const result = params.get("assinatura");
  const plans = useLoad(() => api.plans(), "plans");
  const sub = useLoad(() => api.subscription(), "sub");
  const teams = useLoad(() => api.listTeams().catch(() => [] as Team[]), "teams");
  const billing = useLoad(() => api.billingStatus().catch(() => ({ checkoutOpen: true, message: null })), "billing-status");
  const closed = billing.data?.checkoutOpen === false;
  const [interval, setInterval] = useState<BillingInterval>("anual");
  const [busy, setBusy] = useState<string | null>(null);
  const [teamId, setTeamId] = useState<string>("");
  const [seats, setSeats] = useState<Record<string, number>>({});
  const [error, setError] = useState<string | null>(null);

  const owned = (teams.data ?? []).filter((t) => t.role === "dono");
  const chosenTeam = teamId || owned[0]?.id || "";
  const current = sub.data;
  const paid = !!current && current.plan !== "FREE";

  async function subscribe(p: Plan) {
    if (p.code === "FREE") return;
    setError(null);
    setBusy(p.code);
    try {
      const n = Math.max(p.minSeats, seats[p.code] ?? p.minSeats);
      const url = await api.checkout({ plan: p.code, interval, ...(p.minSeats > 1 ? { seats: n, teamId: chosenTeam } : {}) });
      go(url, () => {
        sub.reload();
        toast({ text: `Plano ${p.name} ativado (modo demonstração, nada foi cobrado).`, tone: "ok" });
      });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível abrir o pagamento agora. Tente de novo em instantes.");
    } finally {
      setBusy(null);
    }
  }

  async function manage() {
    setError(null);
    setBusy("portal");
    try {
      const url = await api.billingPortal();
      go(url, () => {
        sub.reload();
        toast({ text: "Assinatura cancelada (modo demonstração).", tone: "ok" });
      });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "Não foi possível abrir o portal agora. Tente de novo em instantes.");
    } finally {
      setBusy(null);
    }
  }

  return (
    <div>
      <PageHeader title="Planos" sub="Comece de graça, sem cartão. Troque de plano quando precisar de mais." />
      <div className="max-w-[1100px] space-y-4">
        {result === "ok" && <Notice tone="ok">Assinatura confirmada. O plano aparece abaixo assim que o pagamento é confirmado, em poucos segundos.</Notice>}
        {result === "cancelada" && <Notice tone="info">O pagamento foi cancelado e nada foi cobrado. Você pode tentar de novo quando quiser.</Notice>}
        {error && <Notice tone="error">{error}</Notice>}
        {current?.audioNotice && <Notice tone="warn">{current.audioNotice}</Notice>}
        {current?.status === "em_atraso" && <Notice tone="warn">O último pagamento não passou. Atualize a forma de pagamento em “Gerenciar assinatura” para não perder o plano.</Notice>}
        {IS_DEMO && <Notice tone="info">Modo demonstração: assinar ativa o plano na hora e nada é cobrado.</Notice>}
        {closed && <Notice tone="info">{billing.data?.message ?? "Os planos pagos abrem depois do beta. Por enquanto, todo mundo usa o plano Grátis, sem cartão."}</Notice>}

        <CurrentPlan sub={current} loading={sub.loading && !current} manage={manage} busy={busy === "portal"} />

        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-[14px] font-semibold">Escolha o plano</h2>
          <Chips label="Cobrança" value={interval} onChange={setInterval} items={[{ id: "mensal", label: "Mensal" }, { id: "anual", label: "Anual (economize até 25%)" }]} />
        </div>

        {plans.loading && !plans.data ? (
          <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">{[0, 1, 2, 3].map((i) => <Skeleton key={i} className="h-[360px]" />)}</div>
        ) : (
          <ul className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
            {[...(plans.data ?? [])].sort((a, b) => PLAN_ORDER.indexOf(a.code) - PLAN_ORDER.indexOf(b.code)).map((p) => (
              <PlanCard
                key={p.code}
                plan={p}
                interval={interval}
                isCurrent={current?.plan === p.code}
                paid={paid}
                closed={closed}
                busy={busy === p.code}
                disabled={busy !== null}
                owned={owned}
                teamId={chosenTeam}
                setTeamId={setTeamId}
                seats={seats[p.code] ?? p.minSeats}
                setSeats={(n) => setSeats((s) => ({ ...s, [p.code]: n }))}
                onSubscribe={() => void subscribe(p)}
              />
            ))}
          </ul>
        )}
        <p className="text-[12px] leading-[1.5] text-mute">
          Preços em reais, por pessoa por mês. O plano anual é cobrado de uma vez. O áudio fica guardado por 7 dias no Grátis e por 1 ano nos planos pagos; você pode apagar o áudio quando quiser, em qualquer plano.
          Ao voltar para o Grátis, os áudios guardados passam a vencer em 7 dias, e a transcrição e o resumo continuam.
        </p>
      </div>
    </div>
  );
}

function CurrentPlan({ sub, loading, manage, busy }: { sub: Subscription | undefined; loading: boolean; manage: () => void; busy: boolean }) {
  if (loading || !sub) return <Skeleton className="h-[150px]" />;
  const pct = sub.monthlyMinutes ? Math.min(100, Math.round((sub.minutesUsed / sub.monthlyMinutes) * 100)) : 0;
  return (
    <Card aria-labelledby="plano-atual-t">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-3.5">
        <div className="flex items-center gap-2.5">
          <h2 id="plano-atual-t" className="text-[14px] font-semibold">Seu plano</h2>
          <span className="rounded-full bg-azul-soft px-2.5 py-0.5 text-[12px] font-semibold text-azul">{sub.planName}</span>
          {sub.source === "EQUIPE" && <span className="text-[12px] text-mute">licença da equipe</span>}
        </div>
        {sub.canManage && (
          <Button variant="secondary" onClick={manage} disabled={busy}>{busy ? <Spinner /> : null} Gerenciar assinatura</Button>
        )}
      </div>
      <div className="grid gap-5 px-5 py-4 md:grid-cols-3">
        <div>
          <p className="text-[12px] text-mute">Minutos no mês</p>
          <p className="mt-1 text-[14px] font-medium">{sub.minutesUsed.toLocaleString("pt-BR")} de {sub.monthlyMinutes.toLocaleString("pt-BR")} min</p>
          <ProgressBar value={pct / 100} label="Minutos usados no mês" className="mt-2 h-1.5" />
        </div>
        <div>
          <p className="text-[12px] text-mute">Áudio guardado</p>
          <p className="mt-1 text-[14px] font-medium">{retentionLabel(sub.audioRetentionDays)}</p>
          <p className="mt-1 text-[12px] text-ink-2">{sub.audioReplay ? "Você pode ouvir de novo e apagar quando quiser." : "Ouvir de novo é do plano Pro. Apagar é sempre possível."}</p>
        </div>
        <div>
          <p className="text-[12px] text-mute">{sub.status ? (sub.cancelAtPeriodEnd ? "Termina em" : "Renova em") : "Cobrança"}</p>
          <p className="mt-1 text-[14px] font-medium">{sub.currentPeriodEnd ? dateText(sub.currentPeriodEnd) : "Sem cobrança, sem cartão"}</p>
          {sub.source === "EQUIPE" && <p className="mt-1 text-[12px] text-ink-2">{sub.seatsUsed} de {sub.seats} licenças em uso</p>}
          {sub.interval && <p className="mt-1 text-[12px] text-ink-2">Cobrança {sub.interval}</p>}
        </div>
      </div>
    </Card>
  );
}

function PlanCard({ plan, interval, isCurrent, paid, closed, busy, disabled, owned, teamId, setTeamId, seats, setSeats, onSubscribe }: {
  plan: Plan; interval: BillingInterval; isCurrent: boolean; paid: boolean; closed: boolean; busy: boolean; disabled: boolean; owned: Team[];
  teamId: string; setTeamId: (v: string) => void; seats: number; setSeats: (n: number) => void; onSubscribe: () => void;
}) {
  const price = priceOf(plan, interval);
  const isFree = plan.code === "FREE";
  const teamPlan = plan.minSeats > 1;
  const noTeam = teamPlan && owned.length === 0;
  const highlight = plan.code === "PRO";
  return (
    <li className={cx("flex flex-col rounded-xl border bg-white p-5", isCurrent ? "border-azul ring-2 ring-azul-soft" : "border-line")}>
      <div className="flex items-center justify-between gap-2">
        <h3 className="font-display text-[20px] font-extrabold tracking-[-0.03em]">{plan.name}</h3>
        {isCurrent ? <span className="rounded-full bg-azul-soft px-2 py-0.5 text-[11px] font-semibold text-azul">Seu plano</span> : highlight ? <span className="rounded-full bg-sand px-2 py-0.5 text-[11px] font-semibold text-ink-2">Mais escolhido</span> : null}
      </div>
      <p className="mt-3 flex items-baseline gap-1">
        <span className="text-[30px] font-semibold leading-none tracking-[-0.02em]">{isFree ? "R$ 0" : brl(price)}</span>
        <span className="text-[12px] text-mute">{isFree ? "para sempre" : "por pessoa/mês"}</span>
      </p>
      <p className="mt-1 min-h-[18px] text-[12px] text-mute">{isFree ? "Sem cartão" : interval === "anual" ? `cobrado por ano · ${brl(plan.priceMonthlyCents)} no mensal` : "cobrado todo mês"}</p>
      <ul className="mt-4 flex-1 space-y-2">
        {PLAN_FEATURES[plan.code].map((f) => (
          <li key={f} className="flex gap-2 text-[13px] leading-[1.4] text-ink-2"><CheckIcon className="mt-0.5 size-3.5 shrink-0 text-azul" /> {f}</li>
        ))}
        <li className="flex gap-2 text-[13px] leading-[1.4] text-ink-2">
          {plan.audioReplay ? <CheckIcon className="mt-0.5 size-3.5 shrink-0 text-azul" /> : <LockIcon className="mt-0.5 size-3.5 shrink-0 text-mute" />}
          {plan.audioReplay ? "Player do áudio e download" : "Sem player do áudio"} · {minutesLabel(plan.monthlyMinutes)}
        </li>
      </ul>
      {teamPlan && !isCurrent && !paid && !closed && (
        <div className="mt-4 space-y-2 border-t border-line pt-3">
          {noTeam ? (
            <p className="text-[12px] leading-[1.5] text-ink-2">Este plano é de uma equipe. <Link href="/app/conta/#equipes" className="font-semibold text-azul hover:underline">Crie uma equipe</Link> para assinar.</p>
          ) : (
            <>
              <label className="block text-[12px] font-medium text-ink-2">Equipe
                <select value={teamId} onChange={(e) => setTeamId(e.target.value)} className={cx(inputClass, "mt-1")}>
                  {owned.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
                </select>
              </label>
              <label className="block text-[12px] font-medium text-ink-2">Licenças (mínimo {plan.minSeats})
                <input type="number" min={plan.minSeats} max={1000} value={seats} onChange={(e) => setSeats(Math.max(plan.minSeats, Number(e.target.value) || plan.minSeats))} className={cx(inputClass, "mt-1")} />
              </label>
              <p className="text-[12px] text-mute">Total: {brl(price * seats)} por mês{interval === "anual" ? ", cobrado por ano" : ""}</p>
            </>
          )}
        </div>
      )}
      <div className="mt-4">
        {isCurrent ? (
          <span className={buttonClass("secondary", "lg", "w-full cursor-default")}>Plano atual</span>
        ) : isFree ? (
          <span className="block text-center text-[12px] text-mute">Sem cartão. Você continua aqui se cancelar.</span>
        ) : closed ? (
          <span className={buttonClass("secondary", "lg", "w-full cursor-default")}>Abre depois do beta</span>
        ) : paid ? (
          <p className="text-center text-[12px] leading-[1.5] text-mute">Para trocar de plano, use “Gerenciar assinatura”.</p>
        ) : (
          <Button size="lg" className="w-full" onClick={onSubscribe} disabled={disabled || noTeam}>{busy ? <Spinner /> : null} Assinar o {plan.name}</Button>
        )}
      </div>
    </li>
  );
}
