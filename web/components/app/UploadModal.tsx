"use client";

import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { cx } from "@/components/ui/primitives";
import { ApiError, UPLOAD_MIME, api } from "@/lib/api";
import { duration, hoursText, plural } from "@/lib/format";
import type { MeetingType } from "@/lib/types";
import { dailyLeft } from "@/lib/usage";
import { useApp } from "./AppProvider";
import { DailyLeft } from "./DailyLeft";
import { CheckIcon, MicIcon, UploadIcon } from "./icons";
import { Button, Chips, Modal, Notice, ProgressBar, Spinner, inputClass } from "./ui";

const ACCEPT = Object.keys(UPLOAD_MIME);
const MAX_BYTES = 500 * 1024 * 1024;
const MAX_SEC = 2 * 3600;
const TYPES: { id: MeetingType; label: string; hint: string }[] = [
  { id: "geral", label: "Geral", hint: "Resumo em tópicos, decisões e tarefas" },
  { id: "daily", label: "Daily", hint: "Foca no que cada pessoa fez, fará e bloqueios" },
  { id: "1:1", label: "1:1", hint: "Foca em combinados e pontos pessoais" },
  { id: "entrevista", label: "Entrevista", hint: "Perguntas, respostas e pontos de atenção" },
  { id: "aula", label: "Aula", hint: "Conceitos, exemplos e dúvidas" },
  { id: "cliente", label: "Cliente", hint: "Pedidos, prazos e próximos passos" },
];

function probeDuration(file: File): Promise<number> {
  return new Promise((resolve) => {
    const url = URL.createObjectURL(file);
    const el = document.createElement(file.type.startsWith("video") ? "video" : "audio");
    const done = (v: number) => {
      URL.revokeObjectURL(url);
      resolve(v);
    };
    const t = setTimeout(() => done(0), 3000);
    el.preload = "metadata";
    el.onloadedmetadata = () => {
      clearTimeout(t);
      done(Number.isFinite(el.duration) ? el.duration : 0);
    };
    el.onerror = () => {
      clearTimeout(t);
      done(0);
    };
    el.src = url;
  });
}

function size(b: number) {
  const n = (v: number) => v.toFixed(1).replace(".", ",");
  return b >= 1024 ** 3 ? `${n(b / 1024 ** 3)} GB` : b >= 1024 ** 2 ? `${n(b / 1024 ** 2)} MB` : `${Math.max(1, Math.round(b / 1024))} KB`;
}

type Item = {
  id: number;
  file: File;
  dur: number;
  /** Problema que impede o envio (formato, tamanho, cota). Só remover. */
  problem?: string;
  /** Falha do servidor: dá para tentar de novo. */
  error?: string;
  state: "ready" | "sending" | "done";
  pct: number;
};

let nextId = 1;

export function UploadModal() {
  const { uploadOpen, closeUpload, me, toast, bump, track } = useApp();
  const router = useRouter();
  const input = useRef<HTMLInputElement>(null);
  const [items, setItems] = useState<Item[]>([]);
  const [type, setType] = useState<MeetingType>("geral");
  const [title, setTitle] = useState("");
  const [sending, setSending] = useState(false);
  const [drag, setDrag] = useState(false);

  useEffect(() => {
    if (uploadOpen) return;
    const t = setTimeout(() => {
      setItems([]);
      setTitle("");
      setType("geral");
      setSending(false);
    }, 350);
    return () => clearTimeout(t);
  }, [uploadOpen]);

  const patch = (id: number, p: Partial<Item>) => setItems((l) => l.map((x) => (x.id === id ? { ...x, ...p } : x)));

  async function pick(files: FileList | File[] | null | undefined) {
    const list = [...(files ?? [])];
    if (!list.length) return;
    const fresh: Item[] = list.map((file) => ({ id: nextId++, file, dur: 0, state: "ready", pct: 0 }));
    setItems((l) => [...l, ...fresh]);
    // Minutos já reservados pelos arquivos válidos da fila, para a checagem de cota somar tudo.
    let reserved = items.filter((x) => !x.problem).reduce((a, x) => a + x.dur / 60, 0);
    for (const it of fresh) {
      const ext = it.file.name.split(".").pop()?.toLowerCase() ?? "";
      if (!ACCEPT.includes(ext)) {
        patch(it.id, { problem: "Formato não aceito" });
        continue;
      }
      const d = await probeDuration(it.file);
      if (it.file.size > MAX_BYTES || d > MAX_SEC) {
        patch(it.id, { dur: d, problem: "Passa de 500 MB ou 2 horas" });
        continue;
      }
      const today = dailyLeft(me);
      if (today !== null && d && reserved + d / 60 > today) {
        patch(it.id, { dur: d, problem: today ? `Passa dos ${today} min que restam hoje` : "Os minutos de hoje acabaram" });
        continue;
      }
      if (me && d && me.usage.minutesUsed + reserved + d / 60 > me.usage.minutesLimit) {
        patch(it.id, { dur: d, problem: `Passa das ${hoursText(me.usage.minutesLimit)} grátis do mês` });
        continue;
      }
      reserved += d / 60;
      patch(it.id, { dur: d });
    }
  }

  const sendable = items.filter((x) => !x.problem && x.state !== "done");

  async function send() {
    if (!sendable.length) return;
    setSending(true);
    let last: string | null = null;
    let sent = 0;
    const single = sendable.length === 1 && items.length === 1;
    for (const it of sendable) {
      patch(it.id, { state: "sending", pct: 0, error: undefined });
      const name = (single && title.trim()) || it.file.name.replace(/\.[^.]+$/, "").replace(/[_-]+/g, " ");
      try {
        const r = await api.createMeeting(it.file, single ? title.trim() : "", type, it.dur, (f) => patch(it.id, { pct: f }));
        track(r.id, name, r);
        patch(it.id, { state: "done", pct: 1 });
        last = r.id;
        sent++;
      } catch (e) {
        const msg = e instanceof ApiError && e.status === 403 && /diário/i.test(e.message)
          ? "Você chegou ao limite de hoje"
          : e instanceof ApiError && e.status === 403
            ? "Cota do mês esgotada"
            : e instanceof ApiError
              ? e.message
              : "Não deu certo. Tente de novo.";
        patch(it.id, { state: "ready", error: msg });
      }
    }
    setSending(false);
    if (!sent) return;
    bump();
    const failed = sendable.length - sent;
    if (failed === 0) {
      closeUpload();
      toast({ text: sent === 1 ? "Enviado! Estamos processando" : `${sent} arquivos na fila`, sub: "Avisamos quando estiver pronta.", tone: "ok" });
      router.push(sent === 1 && last && items.length === 1 ? `/app/reuniao/?id=${encodeURIComponent(last)}` : "/app/");
    } else {
      toast({ text: `${plural(sent, "arquivo enviado", "arquivos enviados")}, ${plural(failed, "com falha", "com falha")}`, tone: "warn" });
    }
  }

  const typeHint = TYPES.find((t) => t.id === type)?.hint;
  const withError = items.find((x) => x.error);

  return (
    <Modal open={uploadOpen} onClose={closeUpload} title="Importar arquivo de áudio" width={600} closable={!sending}>
      <input ref={input} type="file" multiple accept=".mp3,.m4a,.wav,.webm,.ogg,.mp4,audio/*,video/mp4,video/webm" className="sr-only" tabIndex={-1} onChange={(e) => { void pick(e.target.files); e.target.value = ""; }} />

      <div
        onDragOver={(e) => { e.preventDefault(); setDrag(true); }}
        onDragLeave={() => setDrag(false)}
        onDrop={(e) => { e.preventDefault(); setDrag(false); void pick(e.dataTransfer.files); }}
        className={cx("flex flex-col items-center rounded-lg border border-dashed px-6 py-7 text-center transition-colors", drag ? "border-azul bg-azul-soft" : "border-track bg-bg")}
      >
        <UploadIcon className="size-[22px] text-ink-2" />
        <p className="mt-3 text-[14px] font-medium">
          Arraste os arquivos aqui ou <button type="button" onClick={() => input.current?.click()} disabled={sending} className="text-azul-2 underline underline-offset-2">selecione do computador</button>
        </p>
        <p className="mt-1 text-[12px] text-mute">MP3, M4A, WAV, WEBM, OGG ou MP4 · até 500 MB e 2 horas por arquivo</p>
        <DailyLeft className="mt-1" />
      </div>

      {items.length > 0 && (
        <div className="mt-5">
          <div className="mb-2 flex items-center justify-between">
            <p className="text-[13px] font-semibold">Fila de envio</p>
            <p className="text-[12px] text-mute">{plural(items.length, "arquivo", "arquivos")}</p>
          </div>
          <ul className="flex flex-col gap-2" aria-live="polite">
            {items.map((it) => (
              <li key={it.id} className="flex items-center gap-3 rounded-md border border-line bg-white px-3.5 py-2.5">
                <MicIcon className="size-[18px] shrink-0 text-ink-2" />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-[13px] font-medium">{it.file.name}</p>
                  <p className={cx("text-[12px]", it.problem || it.error ? "text-err" : "text-mute")}>
                    {it.problem ?? it.error ?? `${it.dur ? `${duration(it.dur)} · ` : ""}${size(it.file.size)}`}
                  </p>
                </div>
                {it.state === "sending" ? (
                  <div className="flex w-[170px] items-center gap-2">
                    <ProgressBar value={it.pct} label={`Envio de ${it.file.name}`} className="flex-1" />
                    <span className="w-9 text-right text-[12px] font-medium tabular-nums text-ink-2">{Math.round(it.pct * 100)}%</span>
                  </div>
                ) : it.state === "done" ? (
                  <span className="inline-flex items-center gap-1 text-[12px] font-medium text-ok"><CheckIcon className="size-4" /> Enviado</span>
                ) : (
                  <button type="button" disabled={sending} onClick={() => setItems((l) => l.filter((x) => x.id !== it.id))} className="text-[12px] font-medium text-err hover:underline disabled:opacity-40">Remover</button>
                )}
              </li>
            ))}
          </ul>
        </div>
      )}

      <div className="mt-5 grid gap-3 sm:grid-cols-2">
        <label className="block">
          <span className="mb-1.5 block text-[12px] font-semibold text-ink-2">Título (opcional)</span>
          <input value={title} onChange={(e) => setTitle(e.target.value)} disabled={items.length > 1} placeholder={items.length > 1 ? "Cada arquivo usa o próprio nome" : "Gerado a partir do conteúdo"} maxLength={120} className={inputClass} />
        </label>
        <label className="block">
          <span className="mb-1.5 block text-[12px] font-semibold text-ink-2">Idioma</span>
          <select disabled className={cx(inputClass, "bg-sand")} defaultValue="pt-BR" aria-label="Idioma">
            <option value="pt-BR">Português (Brasil)</option>
          </select>
        </label>
      </div>
      <div className="mt-4">
        <p className="mb-1.5 text-[12px] font-semibold text-ink-2">Tipo de reunião</p>
        <Chips label="Tipo de reunião" items={TYPES} value={type} onChange={setType} />
        <p className="mt-1.5 text-[12px] text-mute">{typeHint}</p>
      </div>

      <p className="mt-4 text-[12px] text-mute">Pode fechar esta janela depois de enviar. Avisamos quando a reunião estiver pronta, e o áudio fica guardado no seu perfil (7 dias no Grátis, 1 ano nos planos pagos).</p>
      {withError && <Notice tone="error" className="mt-3">Algum arquivo não foi enviado. Confira a fila e tente de novo.</Notice>}

      <div className="sticky bottom-0 -mx-6 -mb-6 mt-5 flex justify-end gap-2 border-t border-line bg-white px-6 pb-6 pt-4">
        <Button variant="secondary" onClick={closeUpload} disabled={sending}>Cancelar</Button>
        <Button onClick={() => void send()} disabled={sending || sendable.length === 0}>
          {sending ? (<><Spinner /> Enviando…</>) : sendable.length > 1 ? `Enviar ${sendable.length} arquivos` : "Enviar para a fila"}
        </Button>
      </div>
    </Modal>
  );
}
