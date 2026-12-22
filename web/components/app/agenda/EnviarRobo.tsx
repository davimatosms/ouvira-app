"use client";

import { useState, type FormEvent } from "react";
import { api } from "@/lib/api";
import { erroEmails, lerEmails } from "@/lib/emailsParticipantes";
import { cx } from "@/components/ui/primitives";
import { Button, Modal, Notice, Spinner, inputClass } from "../ui";

/** Janela "Enviar robô agora": link da chamada e, se quiser, os e-mails de quem recebe a transcrição. */
export function EnviarRobo({ aberta, onFechar, onEnviado }: { aberta: boolean; onFechar: () => void; onEnviado: () => void }) {
  const [url, setUrl] = useState("");
  const [emails, setEmails] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");
  const [erroLista, setErroLista] = useState("");

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro("");
    const lidos = lerEmails(emails);
    const invalidos = erroEmails(lidos) ?? "";
    setErroLista(invalidos);
    if (invalidos) return;
    setEnviando(true);
    try {
      await api.joinBot(url, lidos.emails);
      setUrl("");
      setEmails("");
      onEnviado();
    } catch (err) {
      setErro(err instanceof Error && err.message ? err.message : "Não foi possível enviar o robô agora. Confira o link e tente de novo.");
    }
    setEnviando(false);
  }

  return (
    <Modal open={aberta} onClose={onFechar} title="Enviar robô agora" forma="janela" width={520}>
      <form onSubmit={(e) => void enviar(e)}>
        <label htmlFor="ag-link" className="block text-[13px] font-semibold">Link da reunião</label>
        <p id="ag-link-dica" className="text-[12px] leading-[18px] text-mute">Google Meet ou Microsoft Teams que já está acontecendo ou vai começar.</p>
        <input id="ag-link" type="url" inputMode="url" value={url} onChange={(e) => { setUrl(e.target.value); setErro(""); }} placeholder="https://meet.google.com/abc-defg-hij" aria-describedby="ag-link-dica" aria-invalid={erro ? true : undefined} className={cx(inputClass, "mt-2 max-md:h-11")} />
        <label htmlFor="ag-emails" className="mt-5 block text-[13px] font-semibold">E-mails dos participantes <span className="ml-1 font-normal text-mute">(opcional)</span></label>
        <textarea id="ag-emails" rows={2} value={emails} onChange={(e) => { setEmails(e.target.value); setErroLista(""); }} placeholder="ana@cliente.com, bruno@cliente.com" aria-describedby="ag-emails-dica" aria-invalid={erroLista ? true : undefined} className={cx(inputClass.replace("h-9 ", ""), "mt-1 min-h-16 resize-y py-2 leading-[1.5]")} />
        <p id="ag-emails-dica" className="mt-1 text-[12px] leading-[18px] text-mute">Separe por vírgula ou linha. Depois da reunião, quem está nesta lista e o robô viu na chamada recebe a transcrição por e-mail. Quem não entrar na reunião não recebe.</p>
        {erroLista && <Notice tone="error" className="mt-3">{erroLista}</Notice>}
        {erro && <Notice tone="error" className="mt-3">{erro}</Notice>}
        <div className="mt-5 flex justify-end gap-2">
          <Button size="lg" variant="secondary" onClick={onFechar} className="max-md:hidden">Cancelar</Button>
          <Button size="lg" type="submit" disabled={enviando || !url.trim()} className="max-md:h-11 max-md:w-full">{enviando && <Spinner />} Enviar robô</Button>
        </div>
      </form>
    </Modal>
  );
}
