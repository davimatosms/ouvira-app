"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { FEATURES } from "@/lib/features";
import type { ShareInfo } from "@/lib/types";
import { CopyIcon, LinkIcon } from "./icons";
import { Button, Chips, Modal, Notice, Spinner, Switch } from "./ui";

const VALID = [
  { id: "7", label: "7 dias" },
  { id: "30", label: "30 dias" },
  { id: "0", label: "Sem validade" },
];

function expiry(iso: string | null) {
  if (!iso) return "Sem validade";
  return `Expira em ${new Date(iso).toLocaleDateString("pt-BR", { day: "numeric", month: "long" })}`;
}

export function ShareModal({ open, onClose, meetingId, title }: { open: boolean; onClose: () => void; meetingId: string; title: string }) {
  const [info, setInfo] = useState<ShareInfo | null>(null);
  const [include, setInclude] = useState(true);
  const [expiresInDays, setExpiresInDays] = useState("30");
  const [busy, setBusy] = useState(false);
  const [copied, setCopied] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!open || !FEATURES.share) return;
    let alive = true;
    api.getShare(meetingId).then((s) => alive && setInfo(s));
    return () => {
      alive = false;
    };
  }, [open, meetingId]);

  async function create() {
    setBusy(true);
    setError("");
    try {
      setInfo(await api.createShare(meetingId, include, expiresInDays === "0" ? null : Number(expiresInDays)));
    } catch {
      setError("Não foi possível criar o link. Tente de novo.");
    }
    setBusy(false);
  }
  async function revoke() {
    setBusy(true);
    try {
      await api.revokeShare(meetingId);
      setInfo(null);
    } catch {
      setError("Não foi possível revogar o link.");
    }
    setBusy(false);
  }
  async function copy() {
    if (!info) return;
    try {
      await navigator.clipboard.writeText(info.url);
      setCopied(true);
      setTimeout(() => setCopied(false), 2500);
    } catch {
      setError("Seu navegador não deixou copiar. Selecione o link e copie à mão.");
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Compartilhar reunião" width={520}>
      <p className="-mt-3 mb-5 text-[14px] text-ink-2">{title} · quem tiver o link pode abrir.</p>
      {!FEATURES.share ? (
        <Notice tone="info">Compartilhar por link chega em breve. Por enquanto, a reunião fica só no seu perfil.</Notice>
      ) : !info ? (
        <>
          <div className="flex items-start justify-between gap-4 rounded-2xl border border-line p-4">
            <div>
              <p className="text-[15px] font-bold">Incluir transcrição</p>
              <p className="mt-0.5 text-[13px] text-ink-2">Desligado, o link mostra só o resumo, as decisões e as tarefas.</p>
            </div>
            <Switch checked={include} onChange={setInclude} label="Incluir transcrição" />
          </div>
          <p className="mb-2 mt-5 text-[14px] font-bold">O link vale por</p>
          <Chips label="Validade do link" items={VALID} value={expiresInDays} onChange={setExpiresInDays} />
          {error && <Notice tone="error" className="mt-4">{error}</Notice>}
          <Button className="mt-6 w-full" size="lg" onClick={() => void create()} disabled={busy}>
            {busy ? <Spinner /> : <LinkIcon className="size-5" />} Criar link
          </Button>
        </>
      ) : (
        <>
          <div className="flex items-center gap-2 rounded-2xl border border-line bg-bg p-2 pl-4">
            <input readOnly value={info.url} aria-label="Link de compartilhamento" onFocus={(e) => e.target.select()} className="min-w-0 flex-1 bg-transparent text-[14px] focus:outline-none" />
            <Button size="sm" onClick={() => void copy()}><CopyIcon className="size-4" /> {copied ? "Copiado" : "Copiar"}</Button>
          </div>
          <p className="mt-3 text-[14px] font-semibold">{expiry(info.expiresAt)}</p>
          <p className="mt-1 text-[13px] text-ink-2">{info.includeTranscript ? "Inclui a transcrição." : "Sem a transcrição."} Quem tiver o link vê sem precisar de conta. O áudio nunca é compartilhado: ele já foi apagado.</p>
          {error && <Notice tone="error" className="mt-4">{error}</Notice>}
          <Button variant="dangerOutline" className="mt-6" onClick={() => void revoke()} disabled={busy}>Revogar link</Button>
        </>
      )}
    </Modal>
  );
}
