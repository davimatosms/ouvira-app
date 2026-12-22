"use client";

import { useEffect, useRef } from "react";
import { useApp } from "@/components/app/AppProvider";
import { api } from "./api";
import { emCampoDeTexto } from "./campoDeTexto";
import { FEATURES } from "./features";
import { podeAbrirSozinha, reservarPergunta } from "./feedback";

/** Abre a pergunta de feedback sozinha, uma vez por pessoa, em quem está vendo a própria reunião pronta. */
export function usePerguntaFeedback(pronta: boolean, tocando: boolean) {
  const { me, openFeedback, feedbackPrompted } = useApp();
  const ligada = FEATURES.feedback && pronta && me?.feedbackPrompt === true;
  const tocandoRef = useRef(tocando);
  useEffect(() => {
    tocandoRef.current = tocando;
  });

  useEffect(() => {
    if (!ligada) return;
    const inicio = Date.now();
    let vivo = true;
    let etapa: "esperando" | "reservando" | "reservada" = "esperando";
    const livre = () =>
      podeAbrirSozinha({
        esperouMs: Date.now() - inicio,
        tocando: tocandoRef.current,
        digitando: emCampoDeTexto(document.activeElement),
        modalAberto: !!document.querySelector('[aria-modal="true"]'),
        abaVisivel: document.visibilityState === "visible",
      });
    const timer = setInterval(async () => {
      if (etapa === "reservando" || !livre()) return;
      if (etapa === "esperando") {
        etapa = "reservando";
        const pode = await reservarPergunta(api.gravandoAgora, api.claimFeedbackPrompt);
        if (!pode || !vivo) return clearInterval(timer);
        etapa = "reservada";
        // a pessoa pode ter começado a digitar ou a ouvir enquanto o servidor respondia: espera ela terminar
        if (!livre()) return;
      }
      clearInterval(timer);
      feedbackPrompted();
      openFeedback();
    }, 1000);
    return () => {
      vivo = false;
      clearInterval(timer);
    };
  }, [ligada, openFeedback, feedbackPrompted]);
}
