"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { ApiError, api } from "@/lib/api";
import type { CalendarConnection, CalendarId, Integration, IntegrationId } from "@/lib/types";
import { useLoad } from "@/lib/useLoad";
import { cx } from "@/components/ui/primitives";
import { INTEGRATION_NAMES } from "./ExportModal";
import { Button, Notice, Skeleton, Spinner, buttonClass } from "./ui";
import { GoogleUnverifiedNote } from "./GoogleUnverifiedNote";

/** Marca no navegador que a pessoa saiu das boas-vindas para conectar algo (OAuth). Vale por 1 hora. */
const KEY = "ouvira.boas-vindas.conexoes";
const MAX_AGE_MS = 60 * 60 * 1000;
export const ONBOARDING_CONNECTIONS_URL = "/app/boas-vindas/?passo=conexoes";

export function markOnboardingReturn() {
  try {
    localStorage.setItem(KEY, String(Date.now()));
  } catch {
    /* sem localStorage: a pessoa volta pelo menu */
  }
}

export function hasOnboardingReturn(): boolean {
  try {
    const at = Number(localStorage.getItem(KEY));
    return Number.isFinite(at) && at > 0 && Date.now() - at < MAX_AGE_MS;
  } catch {
    return false;
  }
}

export function clearOnboardingReturn() {
  try {
    localStorage.removeItem(KEY);
  } catch {
    /* nada a limpar */
  }
}

/** Aviso nas telas de retorno do OAuth (Agenda e Integrações) para voltar às boas-vindas. */
export function ContinueOnboardingNotice() {
  const [show, setShow] = useState(false);
  // lê depois de montar: a página é estática e o servidor não vê o localStorage
  useEffect(() => {
    if (hasOnboardingReturn()) queueMicrotask(() => setShow(true));
  }, []);
  if (!show) return null;
  return (
    <Notice tone="info">
      <span className="flex flex-wrap items-center justify-between gap-3">
        <span>Você estava nas boas-vindas. Quer continuar de onde parou?</span>
        <Link href={ONBOARDING_CONNECTIONS_URL} className={buttonClass("primary", "sm", "max-md:h-11")}>Continuar as boas-vindas</Link>
      </span>
    </Notice>
  );
}

type Row = { key: string; name: string; hint: string; available: boolean; connected: boolean; account: string | null; connect: () => Promise<string | null> };

const CALENDARS: CalendarId[] = ["google", "outlook"];
const CALENDAR_NAMES: Record<string, string> = { google: "Google Calendar", outlook: "Outlook" };
const INTEGRATION_HINTS: Record<IntegrationId, string> = {
  notion: "Manda o resumo e as tarefas para uma página",
  trello: "Vira cartões numa lista do seu quadro",
  slack: "Posta o resumo num canal",
};

/** Passo das boas-vindas: conectar agendas (Google, Outlook) e integrações (Notion, Trello, Slack). Nunca bloqueia. */
export function OnboardingConnections() {
  const cals = useLoad<CalendarConnection[]>(() => api.calendarConnections(), "boas-vindas-agendas");
  const ints = useLoad<Integration[]>(() => api.integrations(), "boas-vindas-integracoes");
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState("");

  const calendarRows: Row[] = (cals.data ?? [])
    .filter((c) => CALENDARS.includes(c.tipo))
    .map((c) => ({
      key: `cal-${c.tipo}`,
      name: CALENDAR_NAMES[c.tipo] ?? c.label,
      hint: "O robô vê suas reuniões com link e entra para gravar",
      available: c.available,
      connected: c.connected && !c.needsReconnect,
      account: c.accountEmail,
      connect: () => api.connectCalendar(c.tipo),
    }));
  const integrationRows: Row[] = (ints.data ?? []).map((i) => ({
    key: `int-${i.tipo}`,
    name: INTEGRATION_NAMES[i.tipo] ?? i.name,
    hint: INTEGRATION_HINTS[i.tipo] ?? "Envia o resumo e as tarefas",
    available: i.available,
    connected: i.connected,
    account: i.account,
    connect: () => api.connectIntegration(i.tipo),
  }));

  async function connect(row: Row) {
    setBusy(row.key);
    setError("");
    try {
      const url = await row.connect();
      if (url) {
        markOnboardingReturn();
        window.location.assign(url);
        return;
      }
      // modo demonstração: conecta na hora
      if (row.key.startsWith("cal-")) cals.reload();
      else ints.reload();
    } catch (e) {
      setError(e instanceof ApiError && e.status === 503 ? `${row.name} ainda não está disponível.` : `Não foi possível conectar ${row.name} agora. Tente de novo ou pule este passo.`);
    }
    setBusy(null);
  }

  return (
    <div className="mt-6 flex flex-col gap-5">
      <Group title="Agendas" loading={cals.loading && !cals.data} failed={!!cals.error} rows={calendarRows} busy={busy} onConnect={connect} />
      {calendarRows.some((r) => r.key === "cal-google" && r.available && !r.connected) && <GoogleUnverifiedNote className="-mt-3" />}
      <Group title="Para onde mandar o resumo" loading={ints.loading && !ints.data} failed={!!ints.error} rows={integrationRows} busy={busy} onConnect={connect} />
      {error && <Notice tone="error">{error}</Notice>}
    </div>
  );
}

function Group({ title, loading, failed, rows, busy, onConnect }: { title: string; loading: boolean; failed: boolean; rows: Row[]; busy: string | null; onConnect: (r: Row) => void }) {
  return (
    <section>
      <h2 className="mb-2 text-[12px] font-bold uppercase tracking-[0.1em] text-mute">{title}</h2>
      {loading ? (
        <Skeleton className="h-28" />
      ) : failed ? (
        <Notice tone="warn">Não deu para carregar agora. Você pode conectar depois, pelo menu.</Notice>
      ) : (
        <ul className="divide-y divide-line rounded-[18px] border border-line">
          {rows.map((r) => (
            <li key={r.key} className="flex items-center justify-between gap-4 px-4 py-3.5">
              <div className="min-w-0">
                <p className="text-[15px] font-bold">{r.name}</p>
                <p className={cx("truncate text-[13px]", r.connected ? "text-ok" : "text-ink-2")}>
                  {!r.available ? "Disponível em breve" : r.connected ? `Conectado${r.account ? ` · ${r.account}` : ""}` : r.hint}
                </p>
              </div>
              {!r.available ? null : r.connected ? (
                <span className="shrink-0 text-[13px] font-semibold text-ok">Pronto</span>
              ) : (
                <Button size="sm" variant="secondary" disabled={busy !== null} onClick={() => onConnect(r)}>
                  {busy === r.key && <Spinner />} Conectar
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
