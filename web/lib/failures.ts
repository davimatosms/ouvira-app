/**
 * Mensagens da tela de falha por `errorCode` (docs/api-contrato.md, "Códigos de falha").
 * Design: docs/design/app-web-v2 (quadros 31 a 33) e página 08 do FigCraft.
 */
export type FailureCode =
  | "AUDIO_NOT_FOUND"
  | "AUDIO_INVALID"
  | "AUDIO_TOO_LONG"
  | "TRANSCRIPTION_FAILED"
  | "DIARIZATION_FAILED"
  | "SUMMARY_FAILED"
  | "QUOTA_EXCEEDED"
  | "NO_SPEECH"
  | "INTERNAL";

/** O que a ação principal faz: reprocessar o mesmo áudio, enviar outro arquivo ou reprocessar depois de esperar a cota. */
export type FailureAction = "reprocess" | "upload" | "wait";

export type Failure = {
  code: FailureCode;
  title: string;
  text: string;
  action: FailureAction;
  actionLabel: string;
  hint: string;
  /** Etapa que falhou (0 áudio, 1 transcrição, 2 falantes, 3 resumo); null quando não dá para saber. */
  step: number | null;
};

export const FAILURE_STEPS = ["Áudio recebido", "Transcrição", "Separação por falante", "Resumo"] as const;

const HINT: Record<FailureAction, string> = {
  upload: "O arquivo antigo não pode ser reprocessado.",
  reprocess: "Reprocessar não gasta sua cota do mês.",
  wait: "A cota da IA volta em alguns minutos.",
};

const f = (code: FailureCode, title: string, text: string, action: FailureAction, actionLabel: string, step: number | null): Failure => ({ code, title, text, action, actionLabel, hint: HINT[action], step });

export const FAILURES: Record<FailureCode, Failure> = {
  AUDIO_NOT_FOUND: f("AUDIO_NOT_FOUND", "Não encontramos o áudio", "O arquivo desta reunião não estava mais no servidor quando fomos processar. Envie o áudio de novo.", "upload", "Enviar o áudio de novo", 0),
  AUDIO_INVALID: f("AUDIO_INVALID", "Não conseguimos ler o arquivo", "O áudio parece vazio ou corrompido. Confira se ele toca no seu computador e envie de novo, ou envie outro arquivo.", "upload", "Enviar outro áudio", 0),
  AUDIO_TOO_LONG: f("AUDIO_TOO_LONG", "A reunião passa de 2 horas", "O limite é de 2 horas por arquivo. Corte o áudio em partes menores e envie cada parte separada.", "upload", "Enviar em partes", 0),
  TRANSCRIPTION_FAILED: f("TRANSCRIPTION_FAILED", "A transcrição falhou", "Tentamos transcrever o áudio 3 vezes e não deu certo. Seu áudio continua guardado: é só reprocessar.", "reprocess", "Reprocessar", 1),
  DIARIZATION_FAILED: f("DIARIZATION_FAILED", "A separação por falante falhou", "A transcrição ficou pronta, mas não conseguimos separar quem falou o quê. Seu áudio continua guardado: é só reprocessar.", "reprocess", "Reprocessar", 2),
  SUMMARY_FAILED: f("SUMMARY_FAILED", "O resumo falhou", "A transcrição e os falantes ficaram prontos, mas o resumo, as decisões e as tarefas não. Reprocesse para tentar de novo.", "reprocess", "Reprocessar", 3),
  QUOTA_EXCEEDED: f("QUOTA_EXCEEDED", "A IA está no limite de uso", "O limite gratuito da IA que usamos acabou por agora. Ele é compartilhado e volta sozinho: aguarde alguns minutos e reprocesse.", "wait", "Reprocessar mais tarde", null),
  NO_SPEECH: f("NO_SPEECH", "A gravação não tem fala", "Não encontramos fala no áudio desta reunião. Se foi o robô, confira se alguém falou com o microfone ligado enquanto ele estava na chamada. Se foi um arquivo, envie outro.", "upload", "Enviar outro áudio", 1),
  INTERNAL: f("INTERNAL", "Algo deu errado", "Tivemos um problema do nosso lado ao processar esta reunião. Seu áudio continua guardado: tente reprocessar.", "reprocess", "Reprocessar", null),
};

export const FAILURE_CODES = Object.keys(FAILURES) as FailureCode[];

/** Vazio/nulo = sem falha (null). Código desconhecido = INTERNAL. */
export function failureOf(code: string | null | undefined): Failure | null {
  const c = code?.trim();
  if (!c) return null;
  return FAILURES[c as FailureCode] ?? FAILURES.INTERNAL;
}
