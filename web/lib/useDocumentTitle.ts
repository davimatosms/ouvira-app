"use client";

import { useEffect } from "react";
import { tituloAba } from "./tituloAba";

/**
 * Põe "<nome> · Ouvira" na aba enquanto o componente estiver na tela (#272) e devolve o título
 * anterior ao sair. Para títulos fixos de tela, prefira `metadata` no page.tsx.
 */
export function useDocumentTitle(nome?: string | null, reserva?: string) {
  const titulo = tituloAba(nome, reserva);
  useEffect(() => {
    const antes = document.title;
    document.title = titulo;
    return () => {
      document.title = antes;
    };
  }, [titulo]);
}
