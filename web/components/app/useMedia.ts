"use client";

import { useCallback, useSyncExternalStore } from "react";

/** Aparelho sem extensão do Chrome: tela pequena ou só toque (#524). */
export const SEM_EXTENSAO = "(max-width: 767px), (pointer: coarse)";

/** matchMedia como estado. No export estático e no primeiro render devolve false. */
export function useMedia(query: string): boolean {
  const assinar = useCallback((avisar: () => void) => {
    const m = window.matchMedia(query);
    m.addEventListener("change", avisar);
    return () => m.removeEventListener("change", avisar);
  }, [query]);
  return useSyncExternalStore(assinar, () => window.matchMedia(query).matches, () => false);
}
