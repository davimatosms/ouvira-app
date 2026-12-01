import { IS_DEMO } from "./api";

const on = (v: string | undefined) => v === "1" || v === "true";

/**
 * Funções que a API Spring ainda não tem. No modo demo ficam sempre ligadas;
 * no modo real só com NEXT_PUBLIC_FEATURE_ASK / NEXT_PUBLIC_FEATURE_SHARE = "true".
 * Desligadas, aparecem com o selo "Em breve" e nunca chamam a API.
 */
export const FEATURES = {
  ask: IS_DEMO || on(process.env.NEXT_PUBLIC_FEATURE_ASK),
  share: IS_DEMO || on(process.env.NEXT_PUBLIC_FEATURE_SHARE),
} as const;
