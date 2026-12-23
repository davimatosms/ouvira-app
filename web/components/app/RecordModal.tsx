"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { EXTENSION_URL } from "@/lib/extension";
import { EnviarRobo } from "./agenda/EnviarRobo";
import { useApp } from "./AppProvider";
import { DailyLeft } from "./DailyLeft";
import { MicIcon, UploadIcon } from "./icons";
import { Button, Modal, Notice } from "./ui";
import { SEM_EXTENSAO, useMedia } from "./useMedia";

const STEPS = [
  "Instale a extensão da Ouvira no Chrome e entre com a mesma conta.",
  "Abra a reunião no Meet, no Teams ou no Zoom (versão web).",
  "Clique na extensão e em “Começar a gravar”. Avise os participantes antes.",
  "Quando a reunião acabar, clique em “Parar”. Pronto: a gravação vai direto para a sua conta e a Ouvira transcreve, separa quem falou e resume sozinha.",
];

/**
 * "Gravar": com a extensão publicada e no computador, ensina a gravar com ela. Sem ela (ou no celular, onde não
 * existe extensão), oferece o que funciona: chamar o assistente ou importar o arquivo (#524).
 */
export function RecordModal() {
  const { recordOpen, closeRecord, openUpload, toast } = useApp();
  const router = useRouter();
  const celular = useMedia(SEM_EXTENSAO);
  const comExtensao = !!EXTENSION_URL && !celular;
  const [chamar, setChamar] = useState(false);
  const importar = () => { closeRecord(); openUpload(); };
  const aviso = <Notice tone="info" className="mt-4">O áudio fica guardado na sua conta por 7 dias no Grátis e 1 ano nos planos pagos, e você pode apagar quando quiser.</Notice>;
  if (!comExtensao) {
    return (
      <>
        <Modal open={recordOpen} onClose={closeRecord} title="Gravar reunião" width={520}>
          <p className="text-[14px] leading-[1.5] text-ink-2">Chame o assistente para uma reunião do Google Meet ou do Microsoft Teams, ou importe o arquivo de uma gravação (Zoom, gravador do celular).</p>
          <DailyLeft className="mt-3" />
          <div className="mt-4 flex flex-col gap-2">
            <Button size="lg" onClick={() => { closeRecord(); setChamar(true); }}><MicIcon className="size-4" /> Chamar o assistente</Button>
            <Button size="lg" variant="secondary" onClick={importar}><UploadIcon className="size-4" /> Importar arquivo de áudio</Button>
          </div>
          <p className="mt-3 text-[12px] leading-[1.5] text-mute">{EXTENSION_URL ? "A gravação pela extensão funciona só no Chrome do computador." : "A extensão do Chrome, que grava pelo computador, chega em breve."}</p>
          {aviso}
        </Modal>
        <EnviarRobo
          aberta={chamar}
          onFechar={() => setChamar(false)}
          onEnviado={() => {
            setChamar(false);
            toast({ text: "Assistente a caminho. Ele pede para entrar e o anfitrião precisa admitir.", tone: "ok" });
            router.push("/app/agenda/");
          }}
        />
      </>
    );
  }
  return (
    <Modal open={recordOpen} onClose={closeRecord} title="Gravar reunião com a extensão" width={520}>
      <div className="flex items-start gap-3">
        <span className="grid size-10 shrink-0 place-items-center rounded-md bg-azul-soft text-azul"><MicIcon className="size-5" /></span>
        <p className="text-[14px] leading-[1.5] text-ink-2">Você não precisa enviar nada. A reunião aparece em “Reuniões” sozinha, com o status “Transcrevendo…”, e fica pronta em alguns minutos.</p>
      </div>
      <DailyLeft className="mt-3" />
      <ol className="mt-4 flex flex-col gap-2.5 text-[14px] leading-[1.5]">
        {STEPS.map((t, i) => (
          <li key={i} className="flex gap-3"><span className="grid size-6 shrink-0 place-items-center rounded-full bg-azul-soft text-[12px] font-bold text-azul">{i + 1}</span><span>{t}{i === 0 ? <> <a href={EXTENSION_URL} target="_blank" rel="noopener noreferrer" className="font-semibold text-azul underline">Instalar a extensão</a></> : null}</span></li>
        ))}
      </ol>
      {aviso}
      <div className="mt-5 flex flex-wrap items-center justify-between gap-3">
        <button type="button" className="text-[13px] font-medium text-ink-2 underline hover:text-ink" onClick={importar}>Importar arquivo de áudio</button>
        <Button onClick={closeRecord}>Entendi</Button>
      </div>
    </Modal>
  );
}
