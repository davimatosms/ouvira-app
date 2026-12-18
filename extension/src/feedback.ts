// #473: "Enviar feedback" no popup. Quem testa o beta avisa quando algo dá errado; vai para POST /api/feedback
// com a versão da extensão e a plataforma da aba, para dar para achar o problema depois.
import { detectPlatform } from "./util";

export const FEEDBACK_MAX = 2000;
export const MSG_FEEDBACK_OBRIGADO = "Obrigado, recebemos seu feedback.";

const NOMES: Record<string, string> = { "Google Meet": "meet", "Microsoft Teams": "teams", Zoom: "zoom" };

/** "extensao 0.3.0 · meet". Fora de uma reunião, só diz isso (o endereço da aba não vai junto). */
export function contextoFeedback(versao: string, url: string | undefined): string {
  const pf = detectPlatform(url ?? "");
  const onde = pf.ok && NOMES[pf.name] ? NOMES[pf.name] : "fora de reunião";
  return `extensao ${versao} · ${onde}`.slice(0, 100);
}

/** Erro para mostrar antes de enviar, ou "" se o texto pode ir. */
export function erroDoFeedback(texto: string): string {
  const t = texto.trim();
  if (!t) return "Escreva seu feedback.";
  if (t.length > FEEDBACK_MAX) return `O feedback pode ter até ${FEEDBACK_MAX} caracteres.`;
  return "";
}
