/** Cores dos falantes (definidas em app/globals.css, @theme). */
export const SPEAKERS = [
  "var(--color-spk-1)",
  "var(--color-spk-2)",
  "var(--color-spk-3)",
  "var(--color-spk-4)",
  "var(--color-spk-5)",
  "var(--color-spk-6)",
] as const;

export const EASE_SOFT = [0.22, 1, 0.36, 1] as const;

/** Números pseudoaleatórios determinísticos (SSR e cliente iguais). */
export function seeded(seed: number) {
  let s = seed;
  return () => {
    s = (s * 1664525 + 1013904223) % 4294967296;
    return s / 4294967296;
  };
}
