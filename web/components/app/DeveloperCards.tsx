"use client";

import { useState } from "react";
import { ApiError, api } from "@/lib/api";
import type { McpToken, Webhook, WebhookEvent } from "@/lib/types";
import { useLoad } from "@/lib/useLoad";
import { useApp } from "./AppProvider";
import { Button, Card, Modal, Notice, Skeleton, Spinner, inputClass } from "./ui";

const head = "flex items-center justify-between border-b border-line px-5 py-3";
const when = (iso: string) => new Date(iso).toLocaleString("pt-BR", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }).replace(/\./g, "");
const code = "block break-all rounded-md bg-sand px-3 py-2 font-mono text-[12px] text-ink";

const EVENTS: { id: WebhookEvent; label: string; hint: string }[] = [
  { id: "meeting.ready", label: "Reunião pronta", hint: "com resumo, decisões e tarefas" },
  { id: "meeting.failed", label: "Reunião falhou", hint: "com o código do erro" },
  { id: "tasks.created", label: "Tarefas criadas", hint: "as tarefas que a IA encontrou" },
];
const EVENT_LABEL: Record<string, string> = { ...Object.fromEntries(EVENTS.map((e) => [e.id, e.label])), "webhook.test": "Teste" };
const STATUS_LABEL = { PENDING: "Aguardando", PROCESSING: "Enviando", SUCCESS: "Entregue", FAILED: "Falhou" } as const;

async function copy(text: string, ok: string, toast: ReturnType<typeof useApp>["toast"]) {
  try {
    await navigator.clipboard.writeText(text);
    toast({ text: ok, tone: "ok" });
  } catch {
    toast({ text: "Não foi possível copiar. Selecione o texto e copie à mão.", tone: "err" });
  }
}

/* ---------------------------------------------------------------- Webhooks */
export function WebhooksCard() {
  const { toast } = useApp();
  const { data, loading, error, reload } = useLoad<Webhook[]>(() => api.webhooks(), "webhooks");
  const [url, setUrl] = useState("");
  const [events, setEvents] = useState<WebhookEvent[]>(["meeting.ready"]);
  const [busy, setBusy] = useState("");
  const [formError, setFormError] = useState("");
  const [created, setCreated] = useState<Webhook | null>(null);
  const [log, setLog] = useState<Webhook | null>(null);

  const toggle = (e: WebhookEvent) => setEvents((cur) => (cur.includes(e) ? cur.filter((x) => x !== e) : [...cur, e]));

  async function add() {
    setFormError("");
    if (!/^https:\/\//i.test(url.trim())) return setFormError("A URL precisa começar com https://.");
    if (!events.length) return setFormError("Escolha pelo menos um evento.");
    setBusy("novo");
    try {
      const w = await api.createWebhook(url.trim(), events);
      setCreated(w);
      setUrl("");
      reload();
    } catch (e) {
      setFormError(e instanceof ApiError || e instanceof Error ? e.message : "Não foi possível criar o webhook.");
    }
    setBusy("");
  }
  async function act(id: string, fn: () => Promise<unknown>, ok?: string) {
    setBusy(id);
    try {
      await fn();
      if (ok) toast({ text: ok, tone: "ok" });
      reload();
    } catch (e) {
      toast({ text: e instanceof ApiError ? e.message : "Não deu certo. Tente de novo.", tone: "err" });
    }
    setBusy("");
  }

  return (
    <Card id="webhooks" className="scroll-mt-20" aria-labelledby="wh-t">
      <div className={head}><h2 id="wh-t" className="text-[14px] font-semibold">Webhooks</h2></div>
      <div className="px-5 py-4">
        <p className="text-[12px] leading-[1.5] text-mute">O Ouvira avisa o seu sistema (Zapier, Make, n8n ou um servidor seu) quando algo acontece numa reunião. Só endereços https públicos. Cada envio leva a assinatura <code className="font-mono">Ouvira-Signature</code> (HMAC-SHA256) para você conferir que veio de nós, e falhas são tentadas de novo até 5 vezes.</p>
        {loading && !data ? <Skeleton className="mt-4 h-16" /> : error ? <Notice tone="error" className="mt-4">Não foi possível carregar seus webhooks.</Notice> : (
          <ul className="mt-2 divide-y divide-line">
            {(data ?? []).map((w) => (
              <li key={w.id} className="py-3.5">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="min-w-0">
                    <p className="truncate text-[13px] font-medium">{w.url}</p>
                    <p className="text-[12px] text-mute">{w.events.map((e) => EVENT_LABEL[e] ?? e).join(", ")}</p>
                    {!w.active && <p className="text-[12px] font-medium text-err">Desativado{w.disabledReason ? `: ${w.disabledReason}` : ""}</p>}
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <Button size="sm" variant="secondary" disabled={busy === w.id} onClick={() => void act(w.id, () => api.testWebhook(w.id), "Teste enviado. Veja o resultado em Entregas.")}>Testar</Button>
                    <Button size="sm" variant="secondary" onClick={() => setLog(w)}>Entregas</Button>
                    {w.active
                      ? <Button size="sm" variant="secondary" disabled={busy === w.id} onClick={() => void act(w.id, () => api.updateWebhook(w.id, { active: false }))}>Pausar</Button>
                      : <Button size="sm" disabled={busy === w.id} onClick={() => void act(w.id, () => api.updateWebhook(w.id, { active: true }), "Webhook reativado")}>Reativar</Button>}
                    <Button size="sm" variant="dangerOutline" disabled={busy === w.id} onClick={() => void act(w.id, () => api.deleteWebhook(w.id), "Webhook apagado")}>Apagar</Button>
                  </div>
                </div>
              </li>
            ))}
            {data?.length === 0 && <li className="py-3 text-[13px] text-mute">Nenhum webhook ainda.</li>}
          </ul>
        )}

        <form className="mt-3 border-t border-line pt-4" onSubmit={(e) => { e.preventDefault(); void add(); }}>
          <label className="mb-1.5 block text-[13px] font-semibold" htmlFor="wh-url">Novo webhook</label>
          <input id="wh-url" type="url" value={url} onChange={(e) => setUrl(e.target.value)} placeholder="https://seu-sistema.com/ouvira" className={inputClass} />
          <fieldset className="mt-3">
            <legend className="sr-only">Eventos</legend>
            <div className="flex flex-col gap-1.5">
              {EVENTS.map((e) => (
                <label key={e.id} className="flex items-center gap-2 text-[13px]">
                  <input type="checkbox" checked={events.includes(e.id)} onChange={() => toggle(e.id)} className="size-4 accent-azul" />
                  <span><span className="font-medium">{e.label}</span> <span className="text-mute">· {e.hint}</span></span>
                </label>
              ))}
            </div>
          </fieldset>
          {formError && <Notice tone="error" className="mt-3">{formError}</Notice>}
          <Button type="submit" className="mt-3" disabled={busy === "novo" || !url.trim()}>{busy === "novo" ? <Spinner /> : null} Adicionar webhook</Button>
        </form>
      </div>

      {created && (
        <Modal open onClose={() => setCreated(null)} title="Webhook criado" width={520}>
          <p className="-mt-3 mb-3 text-[13px] text-ink-2">Guarde o segredo agora: ele só aparece desta vez. Use para conferir a assinatura de cada envio.</p>
          <code className={code}>{created.secret}</code>
          <p className="mt-3 text-[12px] leading-[1.5] text-mute">A assinatura vem em <code className="font-mono">Ouvira-Signature: t=&lt;hora&gt;,v1=&lt;hash&gt;</code>. O hash é o HMAC-SHA256, em hexadecimal, de <code className="font-mono">&lt;hora&gt;.&lt;corpo&gt;</code> com este segredo. Recuse envios com hora muito antiga.</p>
          <div className="mt-5 flex justify-end gap-2">
            <Button variant="secondary" onClick={() => void copy(created.secret ?? "", "Segredo copiado", toast)}>Copiar segredo</Button>
            <Button onClick={() => setCreated(null)}>Já guardei</Button>
          </div>
        </Modal>
      )}
      {log && <DeliveriesModal webhook={log} onClose={() => setLog(null)} />}
    </Card>
  );
}

function DeliveriesModal({ webhook, onClose }: { webhook: Webhook; onClose: () => void }) {
  const { data, loading, error, reload } = useLoad(() => api.webhookDeliveries(webhook.id), `entregas|${webhook.id}`);
  const [retrying, setRetrying] = useState("");
  const [retryError, setRetryError] = useState("");
  async function retry(deliveryId: string) {
    setRetrying(deliveryId);
    setRetryError("");
    try {
      await api.retryWebhookDelivery(webhook.id, deliveryId);
      reload();
    } catch (e) {
      setRetryError(e instanceof ApiError || e instanceof Error ? e.message : "Não foi possível reenviar.");
    }
    setRetrying("");
  }
  return (
    <Modal open onClose={onClose} title="Entregas" width={640}>
      <p className="-mt-3 mb-3 truncate text-[12px] text-mute">{webhook.url}</p>
      {retryError && <Notice tone="error" className="mb-3">{retryError}</Notice>}
      {loading && !data ? <Skeleton className="h-24" /> : error ? <Notice tone="error">Não foi possível carregar as entregas.</Notice> : data?.length === 0 ? (
        <p className="text-[13px] text-mute">Nenhuma entrega ainda. Use “Testar” para enviar um evento de teste.</p>
      ) : (
        <ul className="divide-y divide-line">
          {(data ?? []).map((d) => (
            <li key={d.id} className="py-2.5">
              <div className="flex items-center justify-between gap-3">
                <p className="text-[13px] font-medium">{EVENT_LABEL[d.event] ?? d.event}</p>
                <span className={d.status === "SUCCESS" ? "text-[12px] font-medium text-ok" : d.status === "FAILED" ? "text-[12px] font-medium text-err" : "text-[12px] font-medium text-warn"}>{STATUS_LABEL[d.status]}{d.statusCode ? ` · HTTP ${d.statusCode}` : ""}</span>
              </div>
              <p className="text-[12px] text-mute">{when(d.createdAt)} · {d.attempts === 1 ? "1 tentativa" : `${d.attempts} tentativas`}{d.status === "PENDING" && d.nextTryAt ? ` · próxima em ${when(d.nextTryAt)}` : ""}</p>
              {d.error && <p className="text-[12px] text-err-dark">{d.error}</p>}
              {d.status === "FAILED" && (
                <Button variant="secondary" size="sm" className="mt-1.5" disabled={retrying !== ""} onClick={() => void retry(d.id)}>
                  {retrying === d.id ? <Spinner /> : null} Reenviar
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}
      <div className="mt-5 flex justify-between gap-2">
        <Button variant="secondary" onClick={reload}>Atualizar</Button>
        <Button onClick={onClose}>Fechar</Button>
      </div>
    </Modal>
  );
}

/* ---------------------------------------------------------------- Conectar ao Claude / ChatGPT (MCP) */
export function McpCard() {
  const { toast } = useApp();
  const { data, loading, error, reload } = useLoad(() => api.mcpInfo(), "mcp");
  const [name, setName] = useState("Claude");
  const [busy, setBusy] = useState("");
  const [fresh, setFresh] = useState<McpToken | null>(null);
  const [formError, setFormError] = useState("");

  async function create() {
    setBusy("novo");
    setFormError("");
    try {
      setFresh(await api.createMcpToken(name.trim()));
      reload();
    } catch (e) {
      setFormError(e instanceof ApiError ? e.message : "Não foi possível criar o token.");
    }
    setBusy("");
  }
  async function revoke(t: McpToken) {
    setBusy(t.id);
    try {
      await api.revokeMcpToken(t.id);
      toast({ text: "Token revogado", tone: "ok" });
      reload();
    } catch {
      toast({ text: "Não foi possível revogar agora.", tone: "err" });
    }
    setBusy("");
  }

  return (
    <Card id="mcp" className="scroll-mt-20" aria-labelledby="mcp-t">
      <div className={head}><h2 id="mcp-t" className="text-[14px] font-semibold">Conectar ao Claude / ChatGPT (MCP)</h2></div>
      <div className="px-5 py-4">
        <p className="text-[12px] leading-[1.5] text-mute">Deixe o Claude ou o ChatGPT consultarem as suas reuniões: resumo, decisões, tarefas, busca na transcrição e perguntas com citações. Só leitura, só o que você já pode ver (as suas e as das equipes). O áudio nunca sai do Ouvira.</p>

        {loading && !data ? <Skeleton className="mt-4 h-20" /> : error || !data ? <Notice tone="error" className="mt-4">Não foi possível carregar os dados do MCP.</Notice> : (
          <>
            <div className="mt-4">
              <p className="mb-1.5 text-[13px] font-semibold">Endereço do servidor</p>
              <div className="flex gap-2">
                <code className={`${code} flex-1`}>{data.serverUrl}</code>
                <Button variant="secondary" onClick={() => void copy(data.serverUrl, "Endereço copiado", toast)}>Copiar</Button>
              </div>
            </div>

            <ul className="mt-4 divide-y divide-line">
              {data.tokens.map((t) => (
                <li key={t.id} className="flex items-center justify-between gap-4 py-3">
                  <div className="min-w-0">
                    <p className="truncate text-[13px] font-medium">{t.name} <span className="font-mono text-[12px] font-normal text-mute">{t.prefix}…</span></p>
                    <p className="text-[12px] text-mute">Criado em {when(t.createdAt)} · {t.lastUsedAt ? `usado em ${when(t.lastUsedAt)}` : "ainda não usado"}</p>
                  </div>
                  <Button size="sm" variant="dangerOutline" disabled={busy === t.id} onClick={() => void revoke(t)}>Revogar</Button>
                </li>
              ))}
              {data.tokens.length === 0 && <li className="py-3 text-[13px] text-mute">Nenhum token ainda.</li>}
            </ul>

            <form className="mt-3 flex gap-2" onSubmit={(e) => { e.preventDefault(); void create(); }}>
              <input value={name} onChange={(e) => setName(e.target.value)} maxLength={60} placeholder="Nome do token (ex.: Claude)" aria-label="Nome do token" className={inputClass} />
              <Button type="submit" disabled={busy === "novo" || !name.trim()}>{busy === "novo" ? <Spinner /> : null} Gerar token</Button>
            </form>
            {formError && <Notice tone="error" className="mt-3">{formError}</Notice>}
            {fresh?.token && (
              <Notice tone="ok" className="mt-3">
                <p className="font-semibold">Copie o token agora: ele só aparece desta vez.</p>
                <code className={`${code} mt-2 bg-white`}>{fresh.token}</code>
                <div className="mt-2 flex gap-2">
                  <Button size="sm" onClick={() => void copy(fresh.token ?? "", "Token copiado", toast)}>Copiar token</Button>
                  <Button size="sm" variant="secondary" onClick={() => setFresh(null)}>Já guardei</Button>
                </div>
              </Notice>
            )}
          </>
        )}

        <div className="mt-5 grid gap-3 sm:grid-cols-2">
          <div className="rounded-md bg-bg px-4 py-3">
            <p className="text-[13px] font-semibold">No Claude</p>
            <ol className="mt-1.5 list-decimal pl-4 text-[12px] leading-[1.6] text-ink-2">
              <li>Abra Configurações, Conectores, e escolha “Adicionar conector personalizado”.</li>
              <li>Cole o endereço do servidor acima.</li>
              <li>Quando pedir autenticação, informe o token como chave de acesso (cabeçalho <code className="font-mono">Authorization: Bearer</code>).</li>
            </ol>
          </div>
          <div className="rounded-md bg-bg px-4 py-3">
            <p className="text-[13px] font-semibold">No ChatGPT</p>
            <ol className="mt-1.5 list-decimal pl-4 text-[12px] leading-[1.6] text-ink-2">
              <li>Ative o modo desenvolvedor em Configurações, Conectores.</li>
              <li>Crie um conector MCP com o endereço do servidor.</li>
              <li>Informe o token como chave de acesso (Bearer).</li>
            </ol>
          </div>
        </div>
        <p className="mt-3 text-[12px] leading-[1.5] text-mute">As telas dos dois serviços mudam com frequência; se algo estiver em outro lugar, procure por “conector personalizado” ou “MCP”. O login com um clique (OAuth) virá numa próxima etapa; por enquanto o acesso é pelo token. Trate o token como uma senha e revogue se vazar.</p>
      </div>
    </Card>
  );
}
