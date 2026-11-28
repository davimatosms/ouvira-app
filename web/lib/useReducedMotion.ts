"use client";

import { useEffect, useState } from "react";

/**
 * Preferência por menos movimento, segura para export estático: começa em `false` (igual ao HTML do
 * servidor) e atualiza depois da montagem, sem divergência de hidratação.
 */
export function usePrefersReducedMotion() {
  const [reduced, setReduced] = useState(false);
  useEffect(() => {
    const mq = window.matchMedia("(prefers-reduced-motion: reduce)");
    const update = () => setReduced(mq.matches);
    update();
    mq.addEventListener("change", update);
    return () => mq.removeEventListener("change", update);
  }, []);
  return reduced;
}
