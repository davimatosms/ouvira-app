"use client";

import { usePathname } from "next/navigation";
import { useEffect, useState } from "react";
import { cx } from "@/components/ui/primitives";
import { ApiError, api } from "@/lib/api";
import { NOTAS, telaDoFeedback } from "@/lib/feedback";
import { RequestId } from "./InviteViews";
import { CheckIcon } from "./icons";
import { Button, Modal, Notice, Spinner } from "./ui";

/** Reunião aberta agora (/app/reuniao/?id=…), para anexar ao feedback. */
function currentMeetingId(): string | null {
  if (typeof window === "undefined" || !window.location.pathname.startsWith("/app/reuniao")) return null;
  return new URLSearchParams(window.location.search).get("id");
}

/** Quadros 08 e 08b da página "10 · Beta fechado": a pergunta da tela, nota ou texto, anexar a reunião; enviando, sucesso e erro. */
export function FeedbackModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { pergunta, context } = telaDoFeedback(usePathname() ?? "");
  const [rating, setRating] = useState<number | null>(null);
  const [text, setText] = useState("");
  const [meeting, setMeeting] = useState<{ id: string; title: string } | null>(null);
  const [attach, setAttach] = useState(false);
  const [state, setState] = useState<"form" | "sending" | "done" | "error">("form");
  const [fail, setFail] = useState<{ msg: string; rid: string }>({ msg: "", rid: "" });

  useEffect(() => {
    const id = open ? currentMeetingId() : null;
    if (!id) return;
    let alive = true;
    api.getMeeting(id).then(
      (m) => alive && m && setMeeting({ id: m.id, title: m.title }),
      () => {},
    );
    return () => {
      alive = false;
    };
  }, [open]);

  function close() {
    if (state === "sending") return;
    setMeeting(null);
    // nada passa para a próxima tela: a resposta vale só para a pergunta que estava aberta
    setRating(null);
    setText("");
    setAttach(false);
    setState("form");
    onClose();
  }

  async function send(e: React.FormEvent) {
    e.preventDefault();
    if (vazio || state === "sending") return;
    setState("sending");
    try {
      await api.sendFeedback({ rating, text: text.trim(), meetingId: meeting && attach ? meeting.id : undefined, context });
      setState("done");
    } catch (err) {
      const e = err instanceof ApiError ? err : null;
      setFail({ msg: e?.status === 429 ? "Você mandou muitos feedbacks seguidos. Espere um minuto e tente de novo." : "Não conseguimos enviar agora. Sua resposta continua aqui: tente de novo em instantes.", rid: e?.requestId ?? "" });
      setState("error");
    }
  }

  const vazio = !rating && !text.trim();
  const sending = state === "sending";
  return (
    <Modal open={open} onClose={close} title={state === "done" ? "Feedback enviado" : pergunta} width={560} closable={!sending}>
      {state === "done" ? (
        <div className="text-center">
          <span className="mx-auto grid size-16 place-items-center rounded-full bg-ok-soft text-ok"><CheckIcon className="size-8" /></span>
          <p className="font-display mt-5 text-[24px] font-extrabold tracking-[-0.035em]">Valeu! Recebemos seu feedback.</p>
          <p className="mx-auto mt-2 max-w-[380px] text-[15px] leading-[1.5] text-ink-2">Lemos tudo o que chega no beta. Se precisarmos de detalhes, respondemos no seu e-mail.</p>
          <Button variant="secondary" size="lg" className="mt-6 w-full" onClick={close}>Fechar</Button>
        </div>
      ) : (
        <form onSubmit={send} noValidate>
          <p className="-mt-2 text-[14px] text-ink-2">Dê uma nota, escreva ou faça os dois. Cada resposta vira ajuste no beta.</p>
          <fieldset className="mt-5" disabled={sending}>
            <legend className="mb-2 text-[13px] font-semibold text-ink-2">Sua nota</legend>
            <div className="grid grid-cols-5 gap-2">
              {NOTAS.map((r, i) => {
                const on = rating === i + 1;
                return (
                  <button key={r} type="button" aria-pressed={on} aria-label={`${i + 1}, ${r}`} onClick={() => setRating(on ? null : i + 1)} className={cx("flex h-14 flex-col items-center justify-center rounded-lg border transition-colors disabled:opacity-60", on ? "border-azul bg-azul text-white" : "border-line bg-white hover:bg-sand")}>
                    <span className="text-[17px] font-extrabold leading-none">{i + 1}</span>
                    <span className={cx("mt-1 text-[11px] font-semibold", on ? "text-white" : "text-mute")}>{r}</span>
                  </button>
                );
              })}
            </div>
          </fieldset>
          <label htmlFor="feedback-texto" className="mt-5 block text-[13px] font-semibold text-ink-2">O que funcionou, o que travou, o que falta? (opcional)</label>
          <textarea
            id="feedback-texto"
            value={text}
            onChange={(e) => {
              setText(e.target.value);
              if (state === "error") setState("form");
            }}
            disabled={sending}
            rows={4}
            maxLength={2000}
            placeholder="Conte com suas palavras. Prints e detalhes ajudam."
            className="mt-2 w-full resize-y rounded-lg border border-line bg-white px-4 py-3 text-[15px] leading-[1.5] text-ink placeholder:text-placeholder focus:border-azul focus:outline-none focus:ring-4 focus:ring-azul-soft disabled:bg-sand disabled:text-mute"
          />
          {meeting && (
            <label className="mt-3 flex cursor-pointer items-start gap-3 text-[15px]">
              <input type="checkbox" checked={attach} disabled={sending} onChange={(e) => setAttach(e.target.checked)} className="mt-0.5 size-5 shrink-0 accent-azul" />
              <span>
                Anexar a reunião “{meeting.title}”
                <span className="block text-[13px] text-mute">A equipe vê de qual reunião você fala, para investigar.</span>
              </span>
            </label>
          )}
          {state === "error" && <Notice tone="error" className="mt-4">{fail.msg}<RequestId id={fail.rid} /></Notice>}
          <div className="mt-6 flex flex-wrap items-center justify-end gap-2">
            <Button variant="ghost" size="lg" onClick={close} disabled={sending}>Cancelar</Button>
            <Button type="submit" size="lg" disabled={sending || vazio}>
              {sending ? <><Spinner /> Enviando…</> : state === "error" ? "Tentar de novo" : "Enviar feedback"}
            </Button>
          </div>
        </form>
      )}
    </Modal>
  );
}
