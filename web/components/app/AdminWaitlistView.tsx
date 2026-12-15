"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import { useLoad } from "@/lib/useLoad";
import type { AdminWaitlist, AdminWaitlistEntry } from "@/lib/types";
import { Button, Card, Notice } from "./ui";

const PAGE = 50;
const INVITE: Record<NonNullable<AdminWaitlistEntry["inviteStatus"]>, string> = { PENDING: "Pendente", USED: "Usado", EXPIRED: "Expirado", REVOKED: "Revogado" };
const brasilia = new Intl.DateTimeFormat("pt-BR", {
  timeZone: "America/Sao_Paulo",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
});

/** Quem entrou na lista de espera, mais recentes primeiro. Só admin vê (a API responde 403 aos outros). */
export function AdminWaitlistView() {
  const { data, loading, error, reload } = useLoad<AdminWaitlist>(() => api.adminWaitlist(PAGE, 0), "admin-lista-espera");
  const [more, setMore] = useState<AdminWaitlistEntry[]>([]);
  const [busy, setBusy] = useState(false);
  const [fail, setFail] = useState<string | null>(null);

  const entries = [...(data?.entries ?? []), ...more];
  const total = data?.total ?? 0;

  async function loadMore() {
    setBusy(true);
    setFail(null);
    try {
      const r = await api.adminWaitlist(PAGE, entries.length);
      setMore((old) => [...old, ...r.entries]);
    } catch (e) {
      setFail(e instanceof Error ? e.message : "Não deu certo. Tente de novo.");
    } finally {
      setBusy(false);
    }
  }

  function refresh() {
    setMore([]);
    reload();
  }

  return (
    <section className="mt-8">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-[17px] font-semibold">Lista de espera</h2>
          <p className="mt-1 text-[14px] text-ink-2">
            {data ? `${total} ${total === 1 ? "e-mail" : "e-mails"}, mais recentes primeiro. Horário de Brasília.` : "E-mails de quem pediu acesso pela landing page."}
          </p>
        </div>
        <Button size="sm" variant="secondary" disabled={loading || busy} onClick={refresh}>Atualizar</Button>
      </div>

      {error && <Notice tone="error" className="mt-3">Não deu para carregar a lista de espera. Tente atualizar.</Notice>}
      {fail && <Notice tone="error" className="mt-3">{fail}</Notice>}

      {data && data.bySource.length > 0 && (
        <Card className="mt-3 p-4">
          <h3 className="text-[14px] font-semibold">Inscrições por origem</h3>
          <p className="mt-0.5 text-[12px] text-mute">Sem os e-mails da equipe. Confirmados entre parênteses.</p>
          <ul className="mt-3 flex flex-wrap gap-2">
            {data.bySource.map((s) => (
              <li key={s.source} className="rounded-full bg-nevoa px-3 py-1 text-[13px]">
                <span className="font-semibold">{s.source}</span> {s.total} <span className="text-mute">({s.confirmed})</span>
              </li>
            ))}
          </ul>
        </Card>
      )}

      <Card className={`mt-3 overflow-x-auto ${loading ? "opacity-60" : ""}`}>
        <table className="w-full text-left text-[13px]">
          <thead>
            <tr className="border-b border-line text-[12px] uppercase tracking-[0.04em] text-mute">
              <th className="px-4 py-2.5 font-semibold">E-mail</th>
              <th className="px-4 py-2.5 font-semibold">Inscrição</th>
              <th className="px-4 py-2.5 font-semibold">Origem</th>
              <th className="px-4 py-2.5 font-semibold">Indicações</th>
              <th className="px-4 py-2.5 font-semibold">Quem</th>
              <th className="px-4 py-2.5 font-semibold">Convite</th>
            </tr>
          </thead>
          <tbody>
            {entries.length === 0 && (
              <tr><td colSpan={6} className="px-4 py-4 text-ink-2">{loading ? "Carregando..." : "Ninguém na lista de espera ainda."}</td></tr>
            )}
            {entries.map((w) => (
              <tr key={w.id} className="border-b border-line last:border-0">
                <td className="px-4 py-2.5 break-all">{w.email}</td>
                <td className="px-4 py-2.5 whitespace-nowrap">{brasilia.format(new Date(w.createdAt))}</td>
                <td className="px-4 py-2.5 text-ink-2">
                  {w.source ?? "—"}
                  {(w.utmCampaign || w.utmMedium || (w.referrer && w.referrer !== w.source)) && (
                    <span className="block text-[12px] text-mute">
                      {[w.utmCampaign, w.utmMedium, w.referrer !== w.source ? w.referrer : null].filter(Boolean).join(" · ")}
                    </span>
                  )}
                </td>
                <td className="px-4 py-2.5 tabular-nums">{w.referrals > 0 ? w.referrals : "—"}</td>
                <td className="px-4 py-2.5">
                  <span className={`inline-block rounded-full px-2 py-0.5 text-[12px] font-semibold ${w.team ? "bg-sand text-ink-2" : "bg-ceu text-ink"}`}>{w.team ? "Equipe" : "Externo"}</span>
                </td>
                <td className="px-4 py-2.5 text-ink-2">{w.inviteStatus ? INVITE[w.inviteStatus] : "—"}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>

      {entries.length < total && (
        <div className="mt-3">
          <Button size="sm" variant="secondary" disabled={busy || loading} onClick={() => void loadMore()}>
            {busy ? "Carregando..." : `Mostrar mais (${total - entries.length} restantes)`}
          </Button>
        </div>
      )}
    </section>
  );
}
