import { IS_DEMO } from "./api";

const on = (v: string | undefined) => v === "1" || v === "true";
const off = (v: string | undefined) => v === "0" || v === "false";

/**
 * Funções que a API Spring ainda não tem. No modo demo ficam sempre ligadas;
 * no modo real só com NEXT_PUBLIC_FEATURE_ASK / NEXT_PUBLIC_FEATURE_SHARE = "true".
 * Desligadas, aparecem com o selo "Em breve" e nunca chamam a API.
 */
export const FEATURES = {
  ask: IS_DEMO || on(process.env.NEXT_PUBLIC_FEATURE_ASK),
  share: IS_DEMO || on(process.env.NEXT_PUBLIC_FEATURE_SHARE),
  /**
   * Beta fechado (etapa 10). A API já tem as rotas (PR #19), então ficam ligadas por padrão.
   * NEXT_PUBLIC_FEATURE_FEEDBACK=false esconde o botão de feedback; NEXT_PUBLIC_FEATURE_INVITES=false
   * volta a tela de entrar ao login simples (sem campo de convite nem leitura de ?convite=).
   */
  feedback: IS_DEMO || !off(process.env.NEXT_PUBLIC_FEATURE_FEEDBACK),
  invites: IS_DEMO || !off(process.env.NEXT_PUBLIC_FEATURE_INVITES),
} as const;
