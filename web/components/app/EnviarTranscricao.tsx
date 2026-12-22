"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { api } from "@/lib/api";
import { erroEmails, lerEmails } from "@/lib/emailsParticipantes";
import { resultadoEnvio } from "@/lib/envioTranscricao";
import { MailIcon } from "@/components/ui/icons";
import { cx } from "@/components/ui/primitives";
import { Button, Modal, Notice, Spinner, inputClass } from "./ui";

/**
 * "Enviar transcrição" (#503): em reunião pronta sem robô, o dono informa quem participou.
 * Só aparece quando a API diz que dá para enviar; nada sai sem o clique no botão da janela.
 */
export function EnviarTranscricao({ meetingId }: { meetingId: string }) {
  const [disponivel, setDisponivel] = useState(false);
  const [aberta, setAberta] = useState(false);
  const [emails, setEmails] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");
  const [resultado, setResultado] = useState<ReturnType<typeof resultadoEnvio> | null>(null);

  useEffect(() => {
    let vivo = true;
    api.participantEmail(meetingId).then((r) => vivo && setDisponivel(r.available)).catch(() => {});
    return () => { vivo = false; };
  }, [meetingId]);

  // o botão de enviar sai da tela: sem isto o foco cairia no body
  const mensagem = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (resultado) mensagem.current?.focus();
  }, [resultado]);

  if (!disponivel) return null;

  function fechar() {
    setAberta(false);
    setResultado(null);
    setErro("");
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    const lidos = lerEmails(emails);
    const problema = erroEmails(lidos) ?? (lidos.emails.length ? "" : "Informe pelo menos um e-mail.");
    setErro(problema);
    if (problema) return;
    setEnviando(true);
    try {
      const r = await api.sendTranscript(meetingId, lidos.emails);
      setResultado(resultadoEnvio(r));
      // com alguém de fora (limite ou falha), a lista fica no campo para tentar de novo
      if (!r.skipped) setEmails("");
    } catch (err) {
      setErro(err instanceof Error && err.message ? err.message : "Não foi possível enviar agora. Tente de novo em instantes.");
    }
    setEnviando(false);
  }

  return (
    <>
      <Button variant="secondary" onClick={() => setAberta(true)}><MailIcon className="size-4" /> Enviar transcrição</Button>
      <Modal open={aberta} onClose={fechar} title="Enviar transcrição" forma="janela" width={520}>
        {resultado ? (
          <>
            <div ref={mensagem} tabIndex={-1} role="status"><Notice tone={resultado.tone}>{resultado.texto}</Notice></div>
            <p className="mt-3 text-[12px] leading-[18px] text-mute">Os e-mails saem em seguida; a entrega não é confirmada aqui. Quem pediu para não receber e-mails de transcrição não recebe, e a Ouvira não informa quem é.</p>
            <div className="mt-5 flex justify-end"><Button size="lg" onClick={fechar} className="max-md:h-11 max-md:w-full">Fechar</Button></div>
          </>
        ) : (
          <form onSubmit={(e) => void enviar(e)}>
            <label htmlFor="et-emails" className="block text-[13px] font-semibold">E-mails dos participantes</label>
            <textarea id="et-emails" rows={3} value={emails} onChange={(e) => { setEmails(e.target.value); setErro(""); }} placeholder="ana@cliente.com, bruno@cliente.com" aria-describedby="et-dica" aria-invalid={erro ? true : undefined} className={cx(inputClass.replace("h-9 ", ""), "mt-1 min-h-20 resize-y py-2 leading-[1.5]")} />
            <p id="et-dica" className="mt-1 text-[12px] leading-[18px] text-mute">Separe por vírgula ou linha, até 50. Informe só quem participou da reunião.</p>
            <Notice tone="warn" className="mt-4">Cada pessoa vai receber por e-mail um link com a transcrição completa desta reunião, sem o áudio. O link continua valendo até a reunião ser apagada.</Notice>
            {erro && <Notice tone="error" className="mt-3">{erro}</Notice>}
            <div className="mt-5 flex justify-end gap-2">
              <Button size="lg" variant="secondary" onClick={fechar} className="max-md:hidden">Cancelar</Button>
              <Button size="lg" type="submit" disabled={enviando || !emails.trim()} className="max-md:h-11 max-md:w-full">{enviando && <Spinner />} Enviar transcrição</Button>
            </div>
          </form>
        )}
      </Modal>
    </>
  );
}
