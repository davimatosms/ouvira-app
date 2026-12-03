export type Status = "QUEUED" | "PROCESSING" | "DONE" | "FAILED";
export type MeetingType = "geral" | "daily" | "1:1" | "entrevista" | "aula" | "cliente";

export type User = { id: string; name: string | null; email: string; avatarUrl: string | null };
export type Me = User & { usage: { minutesUsed: number; minutesLimit: number }; /** Opcional: o backend pode ainda não devolver. */ notifyEmail?: boolean };
export type QueueInfo = { id: string; queuePosition?: number; etaText?: string };
/** Andamento ao vivo (SSE): step 1..4 e progress 0..1. */
export type Live = { status: Status; step: number; progress: number; queuePosition?: number; etaText?: string; /** Só em FAILED (docs/api-contrato.md). */ errorCode?: string };

export type MeetingSummary = {
  id: string;
  title: string;
  type: MeetingType;
  durationSec: number;
  createdAt: string;
  status: Status;
  speakers: number;
  /** Trecho encontrado pela busca (opcional). */
  snippet?: string;
  /** Só em PROCESSING: etapa 0..3 e progresso 0..1. */
  step?: number;
  progress?: number;
};

export type Speaker = { label: string; name: string; color: number };
export type Segment = { speaker: string; startSec: number; endSec: number; text: string };
export type Task = { id: string; meetingId: string; meetingTitle: string; text: string; owner: string | null; due: string | null; done: boolean; startSec: number };

export type Meeting = {
  id: string;
  title: string;
  type: MeetingType;
  status: Status;
  durationSec: number;
  createdAt: string;
  speakers: Speaker[];
  segments: Segment[];
  summary: string;
  decisions: string[];
  tasks: Task[];
  step?: number;
  progress?: number;
  etaText?: string;
  queuePosition?: number;
  /** Só em FAILED: código estável (web/lib/failures.ts). Vazio = sem falha. */
  errorCode?: string;
};

export type Citation = { meetingId: string; meetingTitle: string; startSec: number; quote: string };
export type Answer = { answer: string; citations: Citation[] };
export type ShareInfo = { url: string; includeTranscript: boolean; expiresAt: string | null };
/** GET /api/public/share/{token}: o que a página pública /c/ mostra. Sem ids nem dados da conta do dono. */
export type PublicShare = {
  title: string;
  type: MeetingType;
  createdAt: string;
  durationSec: number;
  speakers: Speaker[];
  summary: string;
  decisions: string[];
  tasks: { text: string; owner: string | null; due: string | null; done: boolean; startSec: number }[];
  includeTranscript: boolean;
  /** null quando o dono não incluiu a transcrição. */
  segments: Segment[] | null;
  expiresAt: string | null;
};
