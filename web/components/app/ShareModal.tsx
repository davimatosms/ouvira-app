"use client";

import { useEffect, useState } from "react";
import { IS_DEMO, api, ApiError } from "@/lib/api";
import type { MeetingTeam, ShareInfo, Status, Team } from "@/lib/types";
import { CheckIcon, LinkIcon } from "./icons";
import { Button, Chips, Modal, Notice, Spinner, Switch } from "./ui";

/** Validades do link (docs/api-contrato.md, Compartilhar): 1 a 30 dias ou sem validade (`null`). */
const VALID = [
  { id: "1", label: "1 dia" },
  { id: "7", label: "7 dias" },
  { id: "30", label: "30 dias" },
  { id: "0", label: "Sem validade" },
] as const;
type Valid = (typeof VALID)[number]["id"];

function expiry(iso: string | null) {
  if (!iso) return "Sem validade";
  return `Expira em ${new Date(iso).toLocaleDateString("pt-BR", { day: "numeric", month: "long" })}`;
}

function errorText(e: unknown, acao: string) {
  const rid = e instanceof ApiError && e.requestId ? ` Código para o suporte: ${e.requestId}` : "";
  if (e instanceof ApiError && e.status === 0) return e.message;
  if (e instanceof ApiError && e.status === 429) return e.message + rid;
  return `Não foi possível ${acao} agora. Tente de novo em instantes.${rid}`;
}

/** Compartilhar com equipes (POST/DELETE /api/meetings/{id}/teams/{teamId}): membros leem; o áudio fica só com a dona. */
function TeamShare({ open, meetingId, status }: { open: boolean; meetingId: string; status: Status }) {
  const [teams, setTeams] = useState<Team[]>([]);
  const [shared, setShared] = useState<MeetingTeam[]>([]);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  useEffect(() => {
    if (!open) return;
    let alive = true;
    Promise.all([api.listTeams(), api.meetingTeams(meetingId)])
      .then(([t, m]) => alive && (setTeams(t), setShared(m)))
      .catch(() => alive && setError("Não foi possível carregar suas equipes."));
    return () => {
      alive = false;
    };
  }, [open, meetingId]);
  if (!teams.length && !error) return null;
  async function toggle(t: Team, on: boolean) {
    setBusy(t.id);
    setError("");
    try {
      if (on) setShared((l) => [...l.filter((x) => x.teamId !== t.id), { teamId: t.id, teamName: t.name, sharedAt: new Date().toISOString() }]);
      else setShared((l) => l.filter((x) => x.teamId !== t.id));
      if (on) await api.shareWithTeam(meetingId, t.id);
      else await api.unshareWithTeam(meetingId, t.id);
    } catch (e) {
      setShared((l) => (on ? l.filter((x) => x.teamId !== t.id) : [...l, { teamId: t.id, teamName: t.name, sharedAt: new Date().toISOString() }]));
      setError(e instanceof ApiError && e.status === 409 ? e.message : "Não foi possível mudar o compartilhamento. Tente de novo.");
    }
    setBusy("");
  }
  return (
    <div className="mb-5 border-b border-line pb-5">
      <p className="mb-1 text-[14px] font-bold">Equipes</p>
      <p className="mb-3 text-[13px] text-ink-2">Os membros leem a transcrição, o resumo e as tarefas. O áudio fica só com você.</p>
      <ul className="flex flex-col">
        {teams.map((t) => {
          const on = shared.some((x) => x.teamId === t.id);
          return (
            <li key={t.id} className="flex items-center justify-between gap-3 py-1.5">
              <span className="text-[14px] font-medium">{t.name}</span>
              <Switch checked={on} onChange={(v) => !busy && status === "DONE" && void toggle(t, v)} label={`Compartilhar com a equipe ${t.name}`} />
            </li>
          );
        })}
      </ul>
      {error && <Notice tone="error" className="mt-3">{error}</Notice>}
    </div>
  );
}

export function ShareModal({ open, onClose, meetingId, title, status: realStatus = "DONE" }: { open: boolean; onClose: () => void; meetingId: string; title: string; status?: Status }) {
  // Modo demo: `?share=processando` na URL simula o 409 (reunião ainda processando).
  const status: Status = IS_DEMO && typeof window !== "undefined" && new URLSearchParams(window.location.search).get("share") === "processando" ? "PROCESSING" : realStatus;
  const [info, setInfo] = useState<ShareInfo | null>(null);
  const [loading, setLoading] = useState(false);
  const [include, setInclude] = useState(false);
  const [days, setDays] = useState<Valid>("7");
  const [busy, setBusy] = useState(false);
  const [copied, setCopied] = useState(false);
  const [error, setError] = useState("");
  const [revoked, setRevoked] = useState(false);
  const [notReady, setNotReady] = useState(false);

  // Ao abrir: limpa o estado da vez anterior (ajuste durante o render, sem efeito em cascata).
  const [wasOpen, setWasOpen] = useState(false);
  if (open !== wasOpen) {
    setWasOpen(open);
    if (open) {
      setError("");
      setRevoked(false);
      setCopied(false);
      setNotReady(status !== "DONE");
      if (status !== "DONE") setInfo(null);
      setLoading(status === "DONE");
    }
  }

  useEffect(() => {
    if (!open || status !== "DONE") return;
    let alive = true;
    api.getShare(meetingId)
      .then((s) => alive && setInfo(s))
      .catch((e) => alive && setError(errorText(e, "carregar o link")))
      .finally(() => alive && setLoading(false));
    return () => {
      alive = false;
    };
  }, [open, meetingId, status]);

  async function create() {
    setBusy(true);
    setError("");
    setRevoked(false);
    try {
      setInfo(await api.createShare(meetingId, include, days === "0" ? null : Number(days), status));
      setCopied(false);
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) setNotReady(true);
      else setError(errorText(e, "gerar o link"));
    }
    setBusy(false);
  }
  async function revoke() {
    setBusy(true);
    setError("");
    try {
      await api.revokeShare(meetingId);
      setInfo(null);
      setRevoked(true);
    } catch (e) {
      setError(errorText(e, "revogar o link"));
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

  const dis = notReady || busy;
  return (
    <Modal open={open} onClose={onClose} title="Compartilhar reunião" width={540}>
      <p className="-mt-3 mb-5 text-[14px] text-ink-2">{title} · quem tiver o link vê sem precisar de conta.</p>
      {notReady && (
        <Notice tone="warn" className="mb-5">
          <strong className="block">Ainda não dá para compartilhar</strong>
          A reunião ainda está sendo processada. Quando ela ficar pronta, você pode gerar o link.
        </Notice>
      )}
      <TeamShare open={open} meetingId={meetingId} status={status} />
      {loading ? (
        <div className="flex items-center gap-2 py-6 text-[14px] text-mute"><Spinner /> Carregando o link…</div>
      ) : (
        <>
          {info && (
            <div className="mb-5 border-b border-line pb-5">
              <p className="mb-2 text-[14px] font-bold">Link ativo</p>
              <div className="flex items-center gap-2 rounded-lg border border-line bg-bg p-1.5 pl-4 focus-within:border-azul focus-within:ring-2 focus-within:ring-azul-soft">
                <input readOnly value={info.url} aria-label="Link de compartilhamento" onFocus={(e) => e.target.select()} className="min-w-0 flex-1 bg-transparent text-[14px] focus:outline-none" />
                <Button size="sm" onClick={() => void copy()}>
                  {copied ? <CheckIcon className="size-4" /> : <LinkIcon className="size-4" />} {copied ? "Copiado" : "Copiar"}
                </Button>
              </div>
              <p className="mt-2 text-[13px] font-semibold text-ink-2" aria-live="polite">
                {expiry(info.expiresAt)} · {info.includeTranscript ? "com a transcrição" : "sem a transcrição"}
              </p>
            </div>
          )}
          {info && <p className="-mt-1 mb-4 text-[14px] font-bold">Gerar outro link</p>}
          <div className="flex items-start justify-between gap-4">
            <div>
              <p className={`text-[15px] font-bold ${notReady ? "text-dot" : ""}`}>Incluir transcrição</p>
              <p className="mt-0.5 text-[13px] text-ink-2">Desligado, o link mostra só o resumo, as decisões e as tarefas.</p>
            </div>
            <Switch checked={include} onChange={(v) => !notReady && setInclude(v)} label="Incluir transcrição" />
          </div>
          <p className={`mb-2 mt-5 text-[15px] font-bold ${notReady ? "text-dot" : ""}`}>O link vale por</p>
          <Chips label="Validade do link" items={[...VALID]} value={days} onChange={(v) => !notReady && setDays(v)} />
          {info && <Notice tone="warn" className="mt-5">Gerar um link novo desativa o atual: quem tiver o link antigo não consegue mais abrir.</Notice>}
          {revoked && <Notice tone="ok" className="mt-5">Link revogado. Quem abrir o endereço antigo vê “Link indisponível”.</Notice>}
          {error && <Notice tone="error" className="mt-5">{error}</Notice>}
          {!info && !notReady && <p className="mt-4 text-[13px] text-mute">O áudio nunca é compartilhado: só o texto.</p>}
          {info ? (
            <div className="mt-6 flex flex-wrap justify-between gap-3">
              <Button variant="dangerOutline" onClick={() => void revoke()} disabled={busy}>Revogar link</Button>
              <Button variant="secondary" onClick={() => void create()} disabled={busy}>{busy ? <Spinner /> : null} Gerar link novo</Button>
            </div>
          ) : (
            <Button className="mt-6 w-full" size="lg" onClick={() => void create()} disabled={dis}>
              {busy ? <Spinner /> : <LinkIcon className="size-5" />} {busy ? "Gerando link…" : error ? "Tentar de novo" : "Gerar link"}
            </Button>
          )}
        </>
      )}
    </Modal>
  );
}
