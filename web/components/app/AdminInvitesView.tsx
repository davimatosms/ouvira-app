"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import { useLoad } from "@/lib/useLoad";
import type { AdminInvite } from "@/lib/types";
import { Button, Card, Notice, inputClass } from "./ui";

const STATUS: Record<AdminInvite["status"], string> = { PENDING: "Pendente", USED: "Usado", EXPIRED: "Expirado", REVOKED: "Revogado" };
const fmt = new Intl.DateTimeFormat("pt-BR", { day: "2-digit", month: "2-digit", year: "numeric" });

/** Convites do beta: o convite vai por e-mail; se não chegar, o admin copia o link e manda por WhatsApp. */
export function AdminInvitesView() {
  const { data, loading, error, reload } = useLoad<AdminInvite[]>(() => api.adminInvites(), "admin-convites");
  const queue = useLoad<number>(() => api.adminInviteQueue(), "admin-convites-fila");
  const [confirmAll, setConfirmAll] = useState(false);
  const [email, setEmail] = useState("");
  const [count, setCount] = useState(5);
  const [busy, setBusy] = useState<string | null>(null);
  const [msg, setMsg] = useState<string | null>(null);
  const [fail, setFail] = useState<string | null>(null);
  const [links, setLinks] = useState<{ email: string; link: string }[]>([]);
  const [copied, setCopied] = useState<string | null>(null);

  async function run(key: string, fn: () => Promise<AdminInvite[]>, done: (r: AdminInvite[]) => string) {
    setBusy(key);
    setFail(null);
    setMsg(null);
    try {
      const r = await fn();
      setLinks((old) => [...r.filter((i) => i.link).map((i) => ({ email: i.email, link: i.link as string })), ...old.filter((o) => !r.some((i) => i.email === o.email))]);
      setMsg(done(r));
      reload();
      queue.reload();
    } catch (e) {
      setFail(e instanceof Error ? e.message : "Não deu certo. Tente de novo.");
    } finally {
      setBusy(null);
    }
  }

  /** Convida todo mundo que falta na lista, em lotes de 200 (limite da API). */
  async function inviteAll(): Promise<AdminInvite[]> {
    const out: AdminInvite[] = [];
    for (;;) {
      const r = await api.adminInviteNext(200);
      out.push(...r);
      if (r.length < 200) return out;
    }
  }

  async function copy(link: string) {
    try {
      await navigator.clipboard.writeText(link);
      setCopied(link);
      setTimeout(() => setCopied((c) => (c === link ? null : c)), 2000);
    } catch {
      setFail("Não foi possível copiar. Selecione o link e copie à mão.");
    }
  }

  const invites = data ?? [];
  return (
    <section className="mt-8" aria-labelledby="convites-beta">
      <h2 id="convites-beta" className="font-display text-[22px] font-extrabold tracking-[-0.015em]">Convites do beta</h2>
      <p className="mt-1 text-[13px] text-ink-2">O convite vai por e-mail. Se a pessoa não receber, copie o link e envie por WhatsApp.</p>

      {fail && <Notice tone="error" className="mt-3">{fail}</Notice>}
      {error && <Notice tone="error" className="mt-3">Não foi possível carregar os convites.</Notice>}
      {msg && <Notice tone="ok" className="mt-3">{msg}</Notice>}

      <div className="mt-3 grid gap-3 md:grid-cols-2">
        <Card className="px-4 py-3.5">
          <h3 className="text-[14px] font-semibold">Convidar um e-mail</h3>
          <form
            className="mt-2 flex gap-2"
            onSubmit={(e) => {
              e.preventDefault();
              const v = email.trim();
              if (!v) return;
              void run("email", async () => [await api.adminInviteEmail(v)], (r) => `Convite criado para ${r[0].email}.`).then(() => setEmail(""));
            }}
          >
            <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="pessoa@exemplo.com" aria-label="E-mail a convidar" className={inputClass} />
            <Button type="submit" disabled={busy !== null}>{busy === "email" ? "Convidando..." : "Convidar"}</Button>
          </form>
        </Card>
        <Card className="px-4 py-3.5">
          <h3 className="text-[14px] font-semibold">Convidar os próximos da lista de espera</h3>
          <form
            className="mt-2 flex gap-2"
            onSubmit={(e) => {
              e.preventDefault();
              const n = Math.min(200, Math.max(1, Math.floor(count) || 1));
              void run("next", () => api.adminInviteNext(n), (r) => (r.length ? `${r.length} convite(s) criado(s).` : "Ninguém na lista de espera para convidar agora."));
            }}
          >
            <input type="number" min={1} max={200} value={count} onChange={(e) => setCount(Number(e.target.value))} aria-label="Quantas pessoas convidar" className={`${inputClass} w-24`} />
            <Button type="submit" disabled={busy !== null} className="shrink-0 whitespace-nowrap">{busy === "next" ? "Convidando..." : "Convidar próximos"}</Button>
          </form>
          {queue.data != null && (
            <div className="mt-2.5 flex flex-wrap items-center gap-2 text-[13px] text-ink-2">
              <span>{queue.data === 1 ? "1 pessoa na lista ainda sem convite." : `${queue.data} pessoas na lista ainda sem convite.`}</span>
              {(queue.data > 0 || busy === "all") && !confirmAll && (
                <Button size="sm" variant="secondary" disabled={busy !== null} onClick={() => setConfirmAll(true)}>{busy === "all" ? "Enviando..." : "Convidar todos"}</Button>
              )}
              {queue.data > 0 && confirmAll && (
                <>
                  <Button
                    size="sm"
                    disabled={busy !== null}
                    onClick={() => {
                      setConfirmAll(false);
                      void run("all", inviteAll, (r) => (r.length ? `${r.length} convite(s) enviado(s).` : "Ninguém na lista de espera para convidar agora."));
                    }}
                  >
                    {`Enviar para ${queue.data}`}
                  </Button>
                  <Button size="sm" variant="secondary" disabled={busy !== null} onClick={() => setConfirmAll(false)}>Cancelar</Button>
                </>
              )}
            </div>
          )}
        </Card>
      </div>

      {links.length > 0 && (
        <Card className="mt-3 px-4 py-3.5">
          <h3 className="text-[14px] font-semibold">Links para enviar</h3>
          <p className="mt-0.5 text-[12px] text-ink-2">Os links só aparecem agora. Se perder, use Reenviar para gerar um novo.</p>
          <ul className="mt-2 space-y-2">
            {links.map((l) => (
              <li key={l.link} className="flex flex-wrap items-center gap-2 text-[13px]">
                <span className="font-semibold">{l.email}</span>
                <code className="min-w-0 flex-1 truncate rounded bg-sand px-2 py-1 text-[12px] text-ink-2">{l.link}</code>
                <Button size="sm" variant="secondary" onClick={() => void copy(l.link)}>{copied === l.link ? "Copiado" : "Copiar link"}</Button>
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
              <th className="px-4 py-2.5 font-semibold">Origem</th>
              <th className="px-4 py-2.5 font-semibold">Status</th>
              <th className="px-4 py-2.5 font-semibold">Expira em</th>
              <th className="px-4 py-2.5" />
            </tr>
          </thead>
          <tbody>
            {invites.length === 0 && (
              <tr><td colSpan={5} className="px-4 py-4 text-ink-2">{loading ? "Carregando..." : "Nenhum convite ainda."}</td></tr>
            )}
            {invites.map((i) => (
              <tr key={i.id} className="border-b border-line last:border-0">
                <td className="px-4 py-2.5">{i.email}</td>
                <td className="px-4 py-2.5 text-ink-2">{i.source ?? "—"}</td>
                <td className="px-4 py-2.5">{STATUS[i.status]}</td>
                <td className="px-4 py-2.5">{i.status === "USED" || i.status === "REVOKED" ? "—" : fmt.format(new Date(i.expiresAt))}</td>
                <td className="px-4 py-2.5 text-right">
                  {(i.status === "PENDING" || i.status === "EXPIRED") && (
                    <span className="inline-flex gap-2">
                      <Button size="sm" variant="secondary" disabled={busy !== null} onClick={() => void run(`r${i.id}`, async () => [await api.adminResendInvite(i.id)], (r) => `Novo link gerado para ${r[0].email}.`)}>Reenviar</Button>
                      {i.status === "PENDING" && (
                        <Button size="sm" variant="dangerOutline" disabled={busy !== null} onClick={() => void run(`v${i.id}`, async () => [await api.adminRevokeInvite(i.id)], (r) => `Convite de ${r[0].email} revogado.`)}>Revogar</Button>
                      )}
                    </span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>
    </section>
  );
}
