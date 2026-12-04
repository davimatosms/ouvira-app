import { IS_DEMO } from "./api";

const off = (v: string | undefined) => v === "0" || v === "false";

/**
 * Perguntar: a API tem POST /api/ask, então fica ligado por padrão (modo real e demo).
 * NEXT_PUBLIC_FEATURE_ASK=false volta o selo "Em breve" e a tela nunca chama a API.
 */
export const FEATURES = {
  ask: IS_DEMO || !off(process.env.NEXT_PUBLIC_FEATURE_ASK),
  /** Compartilhar: a API tem as rotas desde o PR #18. Ligado por padrão; NEXT_PUBLIC_FEATURE_SHARE=false volta o selo "Em breve". */
  share: IS_DEMO || !off(process.env.NEXT_PUBLIC_FEATURE_SHARE),
  /**
   * Beta fechado (etapa 10). A API já tem as rotas (PR #19), então ficam ligadas por padrão.
   * NEXT_PUBLIC_FEATURE_FEEDBACK=false esconde o botão de feedback; NEXT_PUBLIC_FEATURE_INVITES=false
   * volta a tela de entrar ao login simples (sem campo de convite nem leitura de ?convite=).
   */
  feedback: IS_DEMO || !off(process.env.NEXT_PUBLIC_FEATURE_FEEDBACK),
  invites: IS_DEMO || !off(process.env.NEXT_PUBLIC_FEATURE_INVITES),
} as const;
