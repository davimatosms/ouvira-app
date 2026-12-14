"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { ApiError, api } from "@/lib/api";
import { when } from "@/lib/format";
import type { ExportContent, ExportResult, Integration, IntegrationId, IntegrationTarget, Meeting, MeetingExport } from "@/lib/types";
import { Button, Chips, Modal, Notice, Select, Spinner } from "./ui";

export const INTEGRATION_NAMES: Record<IntegrationId, string> = { notion: "Notion", trello: "Trello", slack: "Slack" };
const CONTENT: { id: ExportContent; label: string }[] = [{ id: "tarefas", label: "Tarefas pendentes" }, { id: "resumo", label: "Resumo" }];

function errorText(e: unknown, nome: string) {
  if (e instanceof ApiError) {
    if (e.code === "INTEGRATION_RECONNECT") return `A conexão com o ${nome} venceu. Conecte de novo em Conta e uso.`;
    if (e.status === 0 || e.status === 400 || e.status === 409 || e.status === 429) return e.message;
  }
  return `Não foi possível enviar para o ${nome} agora. Tente de novo em instantes.`;
}

/** "Enviar para…": escolhe o serviço conectado (GET /api/integrations), o destino (/targets) e o que enviar (POST /export). */
export function ExportModal({ open, onClose, meeting }: { open: boolean; onClose: () => void; meeting: Meeting }) {
  const [list, setList] = useState<Integration[] | null>(null);
  const [tipo, setTipo] = useState<IntegrationId | null>(null);
  const [targets, setTargets] = useState<IntegrationTarget[] | null>(null);
  const [targetId, setTargetId] = useState("");
  const [conteudo, setConteudo] = useState<ExportContent>("tarefas");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState<ExportResult | null>(null);
  const [history, setHistory] = useState<MeetingExport[]>([]);
  // A API recusou por já ter recebido esse envio (409 EXPORT_ALREADY_SENT): o próximo clique confirma o reenvio.
  const [confirmar, setConfirmar] = useState(false);
  const openTasks = meeting.tasks.filter((t) => !t.done).length;

  const [wasOpen, setWasOpen] = useState(false);
  if (open !== wasOpen) {
    setWasOpen(open);
    if (open) {
      setList(null);
      setTipo(null);
      setTargets(null);
      setTargetId("");
      setError("");
      setResult(null);
      setHistory([]);
      setConfirmar(false);
      setConteudo(openTasks ? "tarefas" : "resumo");
    }
  }

  useEffect(() => {
    if (!open) return;
    let alive = true;
    api.integrations()
      .then((r) => {
        if (!alive) return;
        const on = r.filter((i) => i.connected);
        setList(on);
        setTipo(on[0]?.tipo ?? null);
      })
      .catch(() => alive && (setList([]), setError("Não foi possível carregar suas integrações agora.")));
    // O histórico só avisa: se não carregar, a janela segue sem a linha "Já enviado".
    api.meetingExports(meeting.id)
      .then((r) => alive && setHistory(r))
      .catch(() => undefined);
    return () => {
      alive = false;
    };
  }, [open, meeting.id]);

  useEffect(() => {
    if (!open || !tipo) return;
    let alive = true;
    api.integrationTargets(tipo)
      .then((r) => {
        if (!alive) return;
        setTargets(r);
        setTargetId(r[0]?.id ?? "");
      })
      .catch((e) => alive && (setTargets([]), setError(errorText(e, INTEGRATION_NAMES[tipo]))));
    return () => {
      alive = false;
    };
  }, [open, tipo]);

  const sentBefore = tipo ? history.find((h) => h.tipo === tipo && h.conteudo === conteudo) : undefined;

  async function send() {
    if (!tipo || !targetId) return;
    setBusy(true);
    setError("");
    try {
      const r = await api.sendTo(meeting.id, tipo, targetId, conteudo, openTasks, !!sentBefore || confirmar);
      setResult(r);
      setHistory((h) => [{ tipo: r.tipo, conteudo: r.conteudo, createdCount: r.created, url: r.url, createdAt: new Date().toISOString() }, ...h]);
    } catch (e) {
      if (e instanceof ApiError && e.code === "EXPORT_ALREADY_SENT") setConfirmar(true);
      setError(errorText(e, INTEGRATION_NAMES[tipo]));
    }
    setBusy(false);
  }

  const loading = list === null || (!!tipo && targets === null);
  return (
    <Modal open={open} onClose={onClose} title="Enviar para…" width={500}>
      <p className="-mt-3 mb-5 text-[14px] text-ink-2">{meeting.title}. O áudio nunca vai junto: só o texto.</p>
      {list === null ? (
        <div className="flex items-center gap-2 py-6 text-[14px] text-mute"><Spinner /> Carregando…</div>
      ) : list.length === 0 ? (
        <Notice tone="info">
          Você ainda não conectou nenhum serviço. <Link href="/app/conta/#integracoes" onClick={onClose} className="font-semibold underline">Conectar Notion, Trello ou Slack</Link>.
        </Notice>
      ) : result ? (
        <Notice tone="ok">
          <strong className="block">Enviado para o {INTEGRATION_NAMES[result.tipo]}</strong>
          {result.conteudo === "tarefas" ? `${result.created} ${result.created === 1 ? "tarefa criada" : "tarefas criadas"}.` : "Resumo enviado."}{" "}
          {result.url && <a href={result.url} target="_blank" rel="noopener noreferrer" className="font-semibold underline">Abrir</a>}
        </Notice>
      ) : (
        <div className="flex flex-col gap-5">
          <div>
            <p className="mb-2 text-[13px] font-semibold">Serviço</p>
            <Chips label="Serviço" items={list.map((i) => ({ id: i.tipo, label: i.name }))} value={tipo ?? list[0].tipo} onChange={(v) => { setTipo(v); setTargets(null); setTargetId(""); setError(""); setConfirmar(false); }} />
          </div>
          <div>
            <p className="mb-2 text-[13px] font-semibold">Destino</p>
            {targets === null ? (
              <div className="flex items-center gap-2 text-[13px] text-mute"><Spinner /> Buscando destinos…</div>
            ) : targets.length === 0 ? (
              <p className="text-[13px] text-mute">Nenhum destino encontrado nesse serviço.</p>
            ) : (
              <Select label="Destino" value={targetId} onChange={(v) => { setTargetId(v); setConfirmar(false); }} items={targets.map((t) => ({ id: t.id, label: t.detail ? `${t.name} · ${t.detail}` : t.name }))} />
            )}
          </div>
          <div>
            <p className="mb-2 text-[13px] font-semibold">O que enviar</p>
            <Chips label="O que enviar" items={CONTENT} value={conteudo} onChange={(v) => { setConteudo(v); setConfirmar(false); }} />
            {conteudo === "tarefas" && <p className="mt-2 text-[12px] text-mute">{openTasks ? `${openTasks} ${openTasks === 1 ? "tarefa pendente vai" : "tarefas pendentes vão"} virar uma por item.` : "Esta reunião não tem tarefas pendentes."}</p>}
          </div>
          {sentBefore && tipo && (
            <Notice tone="info">
              Já enviado para o {INTEGRATION_NAMES[tipo]} · {when(sentBefore.createdAt)}.{" "}
              {sentBefore.url && <a href={sentBefore.url} target="_blank" rel="noopener noreferrer" className="font-semibold underline">Abrir</a>}
            </Notice>
          )}
          {error && <Notice tone="error">{error}</Notice>}
          <Button size="lg" onClick={() => void send()} disabled={busy || loading || !targetId || (conteudo === "tarefas" && !openTasks)}>{busy ? <Spinner /> : null} {sentBefore || confirmar ? "Enviar de novo" : "Enviar"}</Button>
        </div>
      )}
      {error && (result || list?.length === 0) && <Notice tone="error" className="mt-4">{error}</Notice>}
    </Modal>
  );
}
