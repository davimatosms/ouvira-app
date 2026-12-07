export type Status = "QUEUED" | "PROCESSING" | "DONE" | "FAILED";
export type MeetingType = "geral" | "daily" | "1:1" | "entrevista" | "aula" | "cliente";

export type User = { id: string; name: string | null; email: string; avatarUrl: string | null };
export type Me = User & {
  usage: { minutesUsed: number; minutesLimit: number };
  notifyEmail?: boolean;
};
/** GET/PUT /api/me/preferences. */
export type Preferences = { notifyEmail: boolean; recapEmail: boolean; weeklyEmail: boolean };
/** GET/PUT /api/me/training-consent. Aceitar exige `version = currentVersion`. */
export type TrainingConsent = { accepted: boolean; acceptedAt: string | null; version: string | null; currentVersion: string };
/** `tipo` na API. */
export type IntegrationId = "notion" | "trello" | "slack";
/** GET /api/integrations. */
export type Integration = { tipo: IntegrationId; name: string; available: boolean; connected: boolean; account: string | null; connectedAt: string | null };
/** GET /api/integrations/{tipo}/targets (`detail`: quadro do Trello, por exemplo). */
export type IntegrationTarget = { id: string; name: string; detail: string | null };
/** Origem do áudio de uma reunião. */
export type MeetingSource = "upload" | "extension" | "bot_meet" | "bot_teams" | "bot_zoom";

// ---- agenda e robô (Ouvira Notetaker)
/** `tipo` das agendas na API. `demo` é a agenda de mentira (só dev e demonstração). */
export type CalendarId = "google" | "outlook" | "demo";
/** GET /api/calendar/connections. `needsReconnect`: o acesso foi revogado e precisa conectar de novo. */
export type CalendarConnection = { tipo: CalendarId; label: string; available: boolean; connected: boolean; accountEmail: string | null; lastSyncedAt: string | null; needsReconnect: boolean };
/** Quando o robô entra sozinho (`GET/PUT /api/bot/settings`). */
export type AutoJoinRule = "TODAS" | "ORGANIZO" | "EXTERNOS" | "NENHUMA";
export type BotSettings = { rule: AutoJoinRule; botName: string; maxConcurrent: number };
export type MeetingPlatform = "MEET" | "TEAMS" | "ZOOM";
/** Linha do tempo do robô numa reunião. */
export type BotStatus = "AGENDADO" | "ENTRANDO" | "SALA_DE_ESPERA" | "GRAVANDO" | "PROCESSANDO" | "CONCLUIDO" | "NAO_ADMITIDO" | "REMOVIDO" | "OPT_OUT" | "CANCELADO" | "LIMITE" | "ERRO";
/** GET /api/calendar/events. `autoJoin`: escolha neste evento (null = vale a regra); `willJoin`: resultado final. */
export type CalendarEvent = {
  id: string; provider: CalendarId | null; title: string; startsAt: string; endsAt: string;
  platform: MeetingPlatform; platformLabel: string; meetingUrl: string; organizerSelf: boolean; externalGuests: boolean; attendeeCount: number;
  autoJoin: boolean | null; willJoin: boolean; supported: boolean;
  sessionId: string | null; botStatus: BotStatus | null; botDetail: string | null; meetingId: string | null;
};
export type BotSession = {
  id: string; platform: MeetingPlatform; platformLabel: string; title: string; startsAt: string; status: BotStatus; detail: string | null;
  meetingId: string | null; manual: boolean; sharedWithOther: boolean; joinedAt: string | null; leftAt: string | null;
  timeline: { status: BotStatus; at: string; detail: string | null }[];
};
export type ExportContent = "tarefas" | "resumo";
export type ExportResult = { tipo: IntegrationId; conteudo: ExportContent; created: number; url: string | null };
/** Papéis da equipe na API: `dono` e `membro`. */
export type TeamRole = "dono" | "membro";
export type Team = { id: string; name: string; role: TeamRole; memberCount: number; createdAt: string };
export type TeamMember = { userId: string; name: string | null; email: string; role: TeamRole; joinedAt: string };
export type TeamInvite = { id: string; teamId: string; teamName: string; email: string; status: "pendente" | "aceito" | "recusado"; invitedByName: string | null; createdAt: string };
/** Equipe com a qual uma reunião está compartilhada. */
export type MeetingTeam = { teamId: string; teamName: string; sharedAt: string };
/** Escopo da lista de reuniões e tarefas: `minhas` ou `equipe:{id}` (API: ?scope=). */
export type Scope = "minhas" | `equipe:${string}`;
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
  /** Só no escopo de equipe: a reunião é de quem está logado? */
  mine?: boolean;
  /** Só no escopo de equipe: nome de quem gravou. */
  ownerName?: string | null;
  /** De onde veio o áudio (API: `upload`, `extension`, `bot_meet`, `bot_teams`). */
  source?: MeetingSource;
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
  /** Só a dona vê o áudio, apaga, exporta, reprocessa e usa o coach (`mine` vem do detalhe da API). */
  mine: boolean;
  /** Há áudio guardado dentro do prazo; `audioExpiresAt` é o fim do prazo (ISO). */
  audioAvailable: boolean;
  audioExpiresAt?: string;
  topics: Topic[];
  openQuestions: string[];
  speakerStats: SpeakerStat[];
};
export type Topic = { title: string; startSec: number; endSec: number };
/** `label` é o falante (SPEAKER_01); `seconds` o tempo total de fala; `turns` quantas vezes falou. */
export type SpeakerStat = { label: string; seconds: number; percent: number; turns: number };
/** GET /api/meetings/{id}/coach. */
export type FillerCount = { term: string; count: number };
export type SpeakerCoach = {
  label: string; name: string; color: string; talkSeconds: number; talkPercent: number; words: number; wordsPerMinute: number;
  fillers: FillerCount[]; fillerTotal: number; fillersPerMinute: number; longestMonologueSec: number; interruptionsMade: number; interruptionsReceived: number;
};
export type CoachReport = { meetingId: string; durationSec: number; speakers: SpeakerCoach[] };
/** GET /api/me/coach/trends. */
export type CoachTrends = {
  basis: "voce" | "geral"; note: string; meetingsConsidered: number; meetingsIdentified: number;
  averages: { wordsPerMinute: number; fillersPerMinute: number; longestMonologueSec: number; interruptionsMade: number; interruptionsReceived: number };
  topFillers: FillerCount[];
  meetings: { meetingId: string; title: string; createdAt: string; identified: boolean; speakerName: string | null; wordsPerMinute: number; fillersPerMinute: number; longestMonologueSec: number; interruptionsMade: number; interruptionsReceived: number }[];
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
