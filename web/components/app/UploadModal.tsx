"use client";

import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { cx } from "@/components/ui/primitives";
import { ApiError, UPLOAD_MIME, api } from "@/lib/api";
import { duration, hoursText } from "@/lib/format";
import type { MeetingType } from "@/lib/types";
import { useApp } from "./AppProvider";
import { AlertIcon, CheckIcon, CloseIcon, FileIcon, InfoIcon, MicIcon, UploadIcon } from "./icons";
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
  return b >= 1024 ** 3 ? `${(b / 1024 ** 3).toFixed(1).replace(".", ",")} GB` : b >= 1024 ** 2 ? `${Math.round(b / 1024 ** 2)} MB` : `${Math.max(1, Math.round(b / 1024))} KB`;
}

type Problem = { kind: "format" | "size" | "month" | "daily"; title: string; text: string } | null;

const FORMATS = ["MP3", "M4A", "WAV", "WEBM", "OGG", "MP4"];
const FIXES = ["Exportar em MP3", "Dividir em partes"];

/** Etiqueta estática (chip sem ação) usada nas dicas do erro de envio. */
function Tag({ children, check }: { children: string; check?: boolean }) {
  return (
    <span className="inline-flex h-8 items-center gap-1.5 rounded-full border border-line bg-white px-3.5 text-[14px] font-semibold text-ink">
      {check && <CheckIcon className="size-4" />}
      {children}
    </span>
  );
}

export function UploadModal() {
  const { uploadOpen, closeUpload, me, toast, bump, track } = useApp();
  const router = useRouter();
  const input = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [dur, setDur] = useState(0);
  const [type, setType] = useState<MeetingType>("geral");
  const [title, setTitle] = useState("");
  const [problem, setProblem] = useState<Problem>(null);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState("");
  const [drag, setDrag] = useState(false);
  const [sent, setSent] = useState(0);

  useEffect(() => {
    if (uploadOpen) return;
    const t = setTimeout(() => {
      setFile(null);
      setDur(0);
      setTitle("");
      setType("geral");
      setProblem(null);
      setError("");
      setSending(false);
      setSent(0);
    }, 350);
    return () => clearTimeout(t);
  }, [uploadOpen]);

  async function pick(f: File | undefined) {
    if (!f) return;
    setError("");
    setProblem(null);
    setFile(f);
    const ext = f.name.split(".").pop()?.toLowerCase() ?? "";
    if (!ACCEPT.includes(ext)) {
      setProblem({ kind: "format", title: "Esse formato não é aceito", text: "Aceitamos MP3, M4A, WAV, WEBM, OGG e MP4. Se for outro tipo de áudio ou vídeo, converta antes de enviar." });
      return;
    }
    const d = await probeDuration(f);
    setDur(d);
    if (f.size > MAX_BYTES || d > MAX_SEC) {
      setProblem({ kind: "size", title: "O arquivo é grande demais", text: `O limite é de 500 MB e 2 horas por reunião. Este tem ${size(f.size)}${d ? ` e ${duration(d)}` : ""}. Divida em partes ou exporte em MP3.` });
      return;
    }
    if (me && d && me.usage.minutesUsed + d / 60 > me.usage.minutesLimit) {
      setProblem({ kind: "month", title: `Você usou as ${hoursText(me.usage.minutesLimit)} grátis do mês`, text: `O contador zera no dia 1º do próximo mês. Esta reunião tem ${duration(d)} e passaria do limite.` });
      return;
    }
    if (!title) setTitle(f.name.replace(/\.[^.]+$/, "").replace(/[_-]+/g, " "));
  }

  async function send() {
    if (!file || problem) return;
    setSending(true);
    setSent(0);
    setError("");
    try {
      const r = await api.createMeeting(file, title, type, dur, setSent);
      track(r.id, title || file.name, r);
      bump();
      closeUpload();
      toast({ text: "Enviado! Estamos processando", sub: "Avisamos quando estiver pronta.", tone: "ok" });
      router.push(`/app/reuniao/?id=${encodeURIComponent(r.id)}`);
    } catch (e) {
      if (e instanceof ApiError && e.status === 403 && /diário/i.test(e.message)) {
        setProblem({ kind: "daily", title: "Você chegou ao limite de hoje", text: e.message });
      } else if (e instanceof ApiError && e.status === 403) {
        setProblem({ kind: "month", title: me ? `Você usou as ${hoursText(me.usage.minutesLimit)} grátis do mês` : "Você usou as horas grátis do mês", text: `${e.message} O contador zera no dia 1º do próximo mês.` });
      } else if (e instanceof ApiError && e.status === 413) {
        setProblem({ kind: "size", title: "O arquivo é grande demais", text: `${e.message} O limite é de 500 MB e 2 horas por reunião. Divida em partes ou exporte em MP3.` });
      } else {
        setError(e instanceof ApiError ? e.message : "Não deu certo. Tente de novo.");
      }
      setSending(false);
    }
  }

  const typeHint = TYPES.find((t) => t.id === type)?.hint;

  return (
    <Modal open={uploadOpen} onClose={closeUpload} title="Enviar áudio" width={600} closable={!sending}>
      <input ref={input} type="file" accept=".mp3,.m4a,.wav,.webm,.ogg,.mp4,audio/*,video/mp4,video/webm" className="sr-only" tabIndex={-1} onChange={(e) => { void pick(e.target.files?.[0]); e.target.value = ""; }} />

      {!file || problem ? (
        <>
          {problem ? (
            <div role="alert">
              {file && (
                <div className={cx("flex items-center gap-4 rounded-2xl border-[1.5px] p-4", problem.kind === "format" || problem.kind === "size" ? "border-[#F2B8B8] bg-err-soft" : "border-line bg-white")}>
                  {problem.kind === "format" || problem.kind === "size" ? (
                    <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-white text-err"><AlertIcon className="size-[22px]" /></span>
                  ) : (
                    <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-terra-soft text-terra"><MicIcon className="size-[22px]" /></span>
                  )}
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-[15px] font-semibold">{file.name}</p>
                    <p className="text-[13px] text-ink-2">{size(file.size)}{dur ? ` · ${duration(dur)}` : ""}</p>
                  </div>
                  <button type="button" aria-label="Remover arquivo" onClick={() => { setFile(null); setDur(0); setProblem(null); }} className="grid size-8 shrink-0 place-items-center rounded-full text-mute hover:bg-white/70">
                    <CloseIcon className="size-[18px]" />
                  </button>
                </div>
              )}
              <div className={cx("flex items-start gap-2.5", file && "mt-6")}>
                <AlertIcon className="mt-px size-5 shrink-0 text-err" />
                <div>
                  <p className="text-[16px] font-bold text-err">{problem.title}</p>
                  <p className="mt-1.5 text-[14px] leading-[1.55] text-ink-2">{problem.text}</p>
                </div>
              </div>
              {(problem.kind === "format" || problem.kind === "size") && (
                <>
                  <p className="mt-5 text-[12px] font-bold uppercase tracking-[0.08em] text-ink-2">{problem.kind === "format" ? "Formatos aceitos" : "Como resolver"}</p>
                  <div className="mt-2 flex flex-wrap gap-2">
                    {(problem.kind === "format" ? FORMATS : FIXES).map((t) => <Tag key={t} check={problem.kind === "format"}>{t}</Tag>)}
                  </div>
                </>
              )}
              {(problem.kind === "month" || problem.kind === "daily") && me && (
                <>
                  <div className="mt-5 flex items-center justify-between text-[13px]">
                    <span className="font-semibold text-ink-2">Uso em {new Date().toLocaleDateString("pt-BR", { month: "long" })}</span>
                    <span className="font-bold">{hoursText(me.usage.minutesUsed)} de {hoursText(me.usage.minutesLimit)}</span>
                  </div>
                  <ProgressBar value={me.usage.minutesUsed / Math.max(1, me.usage.minutesLimit)} className="mt-2" />
                  {problem.kind === "daily" && (
                    <div className="mt-4 flex items-start gap-3 rounded-[14px] border-[1.5px] border-line bg-bg p-4">
                      <InfoIcon className="mt-px size-5 shrink-0 text-terra" />
                      <div>
                        <p className="text-[14px] font-semibold">O teto diário vale para cada pessoa</p>
                        <p className="text-[12px] text-ink-2">A cota da IA é dividida entre todos. Ainda sobra no mês.</p>
                      </div>
                    </div>
                  )}
                </>
              )}
            </div>
          ) : (
            <div
              onDragOver={(e) => { e.preventDefault(); setDrag(true); }}
              onDragLeave={() => setDrag(false)}
              onDrop={(e) => { e.preventDefault(); setDrag(false); void pick(e.dataTransfer.files[0]); }}
              className={cx("flex flex-col items-center rounded-[20px] border-2 border-dashed px-6 py-10 text-center transition-colors", drag ? "border-terra bg-terra-soft" : "border-terra-line bg-bg")}
            >
              <span className="grid size-14 place-items-center rounded-full bg-terra-soft text-terra">
                <UploadIcon className="size-7" />
              </span>
              <p className="mt-4 text-[17px] font-bold">Arraste o áudio para cá</p>
              <p className="mt-1 text-[14px] text-mute">MP3, M4A, WAV, WEBM, OGG ou MP4 · até 500 MB e 2 horas</p>
            </div>
          )}
          <div className="mt-5 flex flex-wrap justify-end gap-3">
            <Button variant={problem ? "secondary" : "ghost"} onClick={closeUpload}>Cancelar</Button>
            <Button onClick={() => input.current?.click()}>{problem ? <><UploadIcon className="size-[18px]" /> Escolher outro arquivo</> : "Escolher arquivo"}</Button>
          </div>
          {!problem && <p className="mt-4 text-center text-[13px] text-mute">A Ouvira apaga o arquivo assim que terminar de processar.</p>}
        </>
      ) : (
        <>
          <div className="flex items-center gap-3 rounded-2xl border border-line bg-bg p-4">
            <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-terra-soft text-terra"><FileIcon className="size-5" /></span>
            <div className="min-w-0 flex-1">
              <p className="truncate text-[15px] font-semibold">{file.name}</p>
              <p className="text-[13px] text-mute">{size(file.size)}{dur ? ` · ${duration(dur)}` : ""}</p>
            </div>
            <Button variant="ghost" size="sm" onClick={() => input.current?.click()} disabled={sending}>Trocar</Button>
          </div>

          <div className="mt-6">
            <p className="mb-2 text-[14px] font-bold">Tipo de reunião</p>
            <Chips label="Tipo de reunião" items={TYPES} value={type} onChange={setType} />
            <p className="mt-2 text-[13px] text-mute">{typeHint}</p>
          </div>
          <div className="mt-5 grid gap-4 sm:grid-cols-2">
            <label className="block">
              <span className="mb-2 block text-[14px] font-bold">Idioma</span>
              <select disabled className={cx(inputClass, "appearance-none bg-sand")} defaultValue="pt-BR" aria-label="Idioma">
                <option value="pt-BR">Português (Brasil)</option>
              </select>
            </label>
            <label className="block">
              <span className="mb-2 block text-[14px] font-bold">Título (opcional)</span>
              <input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Ex.: Planejamento do Projeto X" maxLength={120} className={inputClass} />
            </label>
          </div>

          <Notice tone="info" className="mt-5">Pode fechar esta janela depois de enviar. Avisamos quando a reunião estiver pronta, e o áudio é apagado em seguida.</Notice>
          {sending && <ProgressBar value={sent} className="mt-4" />}
          {error && <Notice tone="error" className="mt-3">{error}</Notice>}
          <div className="mt-5 flex justify-end gap-3">
            <Button variant="ghost" onClick={closeUpload} disabled={sending}>Cancelar</Button>
            <Button onClick={() => void send()} disabled={sending}>
              {sending ? (<><Spinner /> Enviando… {Math.round(sent * 100)}%</>) : "Enviar para a fila"}
            </Button>
          </div>
        </>
      )}
    </Modal>
  );
}
