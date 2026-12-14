"use client";

import { useApp } from "./AppProvider";
import { MicIcon } from "./icons";
import { Button, Modal, Notice } from "./ui";

const STEPS = [
  "Instale a extensão da Ouvira no Chrome e entre com a mesma conta.",
  "Abra a reunião no Meet, no Teams ou no Zoom (versão web).",
  "Clique na extensão e em “Começar a gravar”. Avise os participantes antes.",
  "Quando a reunião acabar, clique em “Parar”. Pronto: a gravação vai direto para a sua conta e a Ouvira transcreve, separa quem falou e resume sozinha.",
];

/** Link da extensão na Chrome Web Store. Sem ele, o modal avisa que a extensão ainda não foi publicada. */
const EXTENSION_URL = process.env.NEXT_PUBLIC_EXTENSION_URL;

/** Explica o caminho principal: gravar com a extensão. Importar arquivo fica como opção secundária. */
export function RecordModal() {
  const { recordOpen, closeRecord, openUpload } = useApp();
  const importar = () => { closeRecord(); openUpload(); };
  return (
    <Modal open={recordOpen} onClose={closeRecord} title="Gravar reunião com a extensão" width={520}>
      <div className="flex items-start gap-3">
        <span className="grid size-10 shrink-0 place-items-center rounded-md bg-azul-soft text-azul"><MicIcon className="size-5" /></span>
        <p className="text-[14px] leading-[1.5] text-ink-2">Você não precisa enviar nada. A reunião aparece em “Reuniões” sozinha, com o status “Transcrevendo…”, e fica pronta em alguns minutos.</p>
      </div>
      <ol className="mt-4 flex flex-col gap-2.5 text-[14px] leading-[1.5]">
        {STEPS.map((t, i) => (
          <li key={i} className="flex gap-3"><span className="grid size-6 shrink-0 place-items-center rounded-full bg-azul-soft text-[12px] font-bold text-azul">{i + 1}</span><span>{t}{i === 0 && EXTENSION_URL ? <> <a href={EXTENSION_URL} target="_blank" rel="noopener noreferrer" className="font-semibold text-azul underline">Instalar a extensão</a></> : null}</span></li>
        ))}
      </ol>
      {!EXTENSION_URL ? (
        <Notice tone="warn" className="mt-4">A extensão ainda não está na Chrome Web Store. Por enquanto, importe o arquivo de áudio da reunião.</Notice>
      ) : null}
      <Notice tone="info" className="mt-4">O áudio fica guardado na sua conta por 7 dias no Grátis e 1 ano nos planos pagos, e você pode apagar quando quiser.</Notice>
      <div className="mt-5 flex flex-wrap items-center justify-between gap-3">
        {EXTENSION_URL ? (
          <>
            <button type="button" className="text-[13px] font-medium text-ink-2 underline hover:text-ink" onClick={importar}>Importar arquivo de áudio</button>
            <Button onClick={closeRecord}>Entendi</Button>
          </>
        ) : (
          <>
            <Button variant="secondary" onClick={closeRecord}>Entendi</Button>
            <Button onClick={importar}>Importar arquivo de áudio</Button>
          </>
        )}
      </div>
    </Modal>
  );
}
