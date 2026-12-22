export type Status = "LIVE" | "QUEUED" | "PROCESSING" | "DONE" | "FAILED";
/** Trecho da transcrição ao vivo (SSE `live.segment`): ainda sem falante. */
export type LiveSegment = { id: string; startMs: number; endMs: number; text: string };
/** `GET /api/meetings/{id}/live`: estado da reunião ao vivo para a tela abrir no meio dela. */
export type LiveView = { id: string; transcribedMs: number; notesMd: string | null; notesUpdatedAt: string | null; segments: LiveSegment[]; paused?: boolean };
export type MeetingType = "geral" | "daily" | "1:1" | "entrevista" | "aula" | "cliente";

/** onboarded: já passou pelas boas-vindas (ausente em API antiga ou no modo demo). */
export type User = { id: string; name: string | null; email: string; avatarUrl: string | null; onboarded?: boolean };
export type Me = User & {
  usage: { minutesUsed: number; minutesLimit: number; minutesToday?: number; dailyLimit?: number };
  notifyEmail?: boolean;
  /** O e-mail está em ADMIN_EMAILS: o menu mostra o painel do admin. A API continua decidindo o acesso. */
  admin?: boolean;
  /** A pergunta de feedback ainda pode abrir sozinha (uma vez por pessoa). */
  feedbackPrompt?: boolean;
};
/** Planos e cobrança (GET /api/plans, GET /api/me/subscription). Preços em centavos de real, por usuário por mês. */
export type PlanCode = "FREE" | "PRO" | "EQUIPE" | "EMPRESA";
export type BillingInterval = "mensal" | "anual";
export type Plan = {
  code: PlanCode; name: string; priceMonthlyCents: number; priceAnnualCents: number; minSeats: number;
  monthlyMinutes: number; audioRetentionDays: number; audioReplay: boolean; entitlements: string[];
};
export type Subscription = {
  plan: PlanCode; planName: string;
  /** PESSOAL (assinatura da própria pessoa), EQUIPE (licença de uma equipe) ou null (Grátis). */
  source: "PESSOAL" | "EQUIPE" | null; teamId: string | null;
  interval: BillingInterval | null; status: "incompleta" | "ativa" | "em_atraso" | "cancelada" | null;
  seats: number; seatsUsed: number; currentPeriodEnd: string | null; cancelAtPeriodEnd: boolean;
  /** Só quem paga (dono da assinatura) abre o portal. */
  canManage: boolean; monthlyMinutes: number; minutesUsed: number; audioRetentionDays: number; audioReplay: boolean;
  entitlements: string[];
  /** Aviso depois de voltar para o Grátis: o áudio guardado passou a vencer em poucos dias. */
  audioNotice: string | null;
  /** `demo` quando a API roda sem Stripe (nada é cobrado). */
  provider: string | null;
};
export type CheckoutInput = { plan: Exclude<PlanCode, "FREE">; interval: BillingInterval; seats?: number; teamId?: string };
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
/** Eventos de webhook (API: /api/webhooks). */
export type WebhookEvent = "meeting.ready" | "meeting.failed" | "tasks.created";
export type Webhook = { id: string; url: string; events: WebhookEvent[]; active: boolean; failureCount: number; disabledReason: string | null; createdAt: string; /** Só na criação: aparece uma vez. */ secret?: string };
export type WebhookDelivery = { id: string; event: string; status: "PENDING" | "PROCESSING" | "SUCCESS" | "FAILED"; attempts: number; statusCode: number | null; error: string | null; createdAt: string; nextTryAt: string | null; deliveredAt: string | null };
/** Servidor MCP (Claude e ChatGPT): GET /api/mcp. `token` só vem na criação. */
export type McpToken = { id: string; name: string; prefix: string; createdAt: string; lastUsedAt: string | null; token?: string };
export type McpInfo = { serverUrl: string; tokens: McpToken[] };
/** Origem do áudio de uma reunião. */
export type MeetingSource = "upload" | "extension" | "bot_meet" | "bot_teams" | "bot_zoom";

// ---- agenda e robô (Ouvira Notetaker)
/** `tipo` das agendas na API. `demo` é a agenda de mentira (só dev e demonstração). */
export type CalendarId = "google" | "outlook" | "demo";
/**
 * GET /api/calendar/connections. `needsReconnect`: o acesso foi revogado e precisa conectar de novo.
 * `needsEditScope`: dá para pôr o robô no convite, mas falta conectar de novo para dar a permissão (#472).
 * `syncedUntil`: até que data a agenda foi lida; ausente ou null quando a API ainda não sabe.
 */
export type CalendarConnection = { tipo: CalendarId; label: string; available: boolean; connected: boolean; accountEmail: string | null; lastSyncedAt: string | null; needsReconnect: boolean; needsEditScope?: boolean; syncedUntil?: string | null };
/** Quando o robô entra sozinho (`GET/PUT /api/bot/settings`). */
export type AutoJoinRule = "TODAS" | "ORGANIZO" | "EXTERNOS" | "NENHUMA";
export type BotSettings = { rule: AutoJoinRule; botName: string; maxConcurrent: number; inviteEmail: string | null };
export type MeetingPlatform = "MEET" | "TEAMS" | "ZOOM";
/** Linha do tempo do robô numa reunião. */
export type BotStatus = "AGENDADO" | "ENTRANDO" | "SALA_DE_ESPERA" | "GRAVANDO" | "PROCESSANDO" | "CONCLUIDO" | "NAO_ADMITIDO" | "REMOVIDO" | "OPT_OUT" | "CANCELADO" | "LIMITE" | "ERRO";
/** GET /api/calendar/events. `autoJoin`: escolha neste evento (null = vale a regra); `willJoin`: resultado final. */
export type CalendarEvent = {
  id: string; provider: CalendarId | null; title: string; startsAt: string; endsAt: string;
  platform: MeetingPlatform; platformLabel: string; meetingUrl: string; organizerSelf: boolean; externalGuests: boolean; attendeeCount: number;
  autoJoin: boolean | null; willJoin: boolean; supported: boolean;
  sessionId: string | null; botStatus: BotStatus | null; botDetail: string | null; meetingId: string | null;
  /** Série da reunião repetida (#422); null quando não repete. `seriesAutoJoin`: escolha feita para a série toda (null = regra geral). */
  seriesId: string | null; seriesAutoJoin: boolean | null;
  /** O robô está entre os convidados (#472); null ou ausente quando não dá para pôr o robô no convite deste evento. */
  botInvited?: boolean | null;
};
export type BotSession = {
  id: string; platform: MeetingPlatform; platformLabel: string; title: string; startsAt: string; status: BotStatus; detail: string | null;
  meetingId: string | null; manual: boolean; sharedWithOther: boolean; joinedAt: string | null; leftAt: string | null;
  timeline: { status: BotStatus; at: string; detail: string | null }[];
};
export type ExportContent = "tarefas" | "resumo";
export type ExportResult = { tipo: IntegrationId; conteudo: ExportContent; created: number; url: string | null };
/** Um envio que deu certo (GET /api/meetings/{id}/exports), do mais novo ao mais antigo. */
export type MeetingExport = { tipo: IntegrationId; conteudo: ExportContent; createdCount: number; url: string | null; createdAt: string };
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
  /** O plano da dona deixa ouvir o áudio de novo (planos pagos). No Grátis o player fica travado. */
  playbackAllowed: boolean;
  topics: Topic[];
  openQuestions: string[];
  speakerStats: SpeakerStat[];
  /** Nomes que o robô viu na chamada, para sugerir no lugar de "Falante N" (#454). Só para a dona; vazio ou ausente fora disso. */
  participants?: string[];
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
/** GET /api/meetings/{id}/engajamento: sentimento e engajamento estimados só pela fala (sem vídeo). */
export type Mood = { label: "positivo" | "neutro" | "negativo"; score: number; reason: string | null };
export type SpeakerEngagement = { score: number; questions: number; turns: number; acknowledgments: number; avgResponseSec: number | null; talkPercent: number; reasons: string[] };
export type MeetingInsights = {
  meetingId: string;
  /** Só a dona vê todos os falantes; membro de equipe vê os agregados e, no máximo, a própria linha. */
  detailed: boolean;
  tone: Mood | null;
  topics: { title: string; label: Mood["label"]; score: number }[];
  engagement: { score: number; level: "alto" | "médio" | "baixo"; reasons: string[] };
  speakers: { label: string; name: string; color: string; sentiment: Mood | null; engagement: SpeakerEngagement | null }[];
  note: string;
};
/** GET /api/me/coach/trends/semanal?semanas=N: uma linha por semana (segunda-feira), métricas nulas sem reunião. */
export type CoachWeek = {
  weekStart: string; meetings: number; identified: number;
  wordsPerMinute: number | null; fillersPerMinute: number | null; longestMonologueSec: number | null;
  interruptionsMade: number | null; engagement: number | null; sentiment: number | null;
};
export type CoachWeekly = { weeks: number; note: string; series: CoachWeek[] };

export type Citation = { meetingId: string; meetingTitle: string; startSec: number; quote: string };
export type Answer = { answer: string; citations: Citation[] };
/** GET /api/ask/history: uma pergunta já feita, com a resposta e as citações. */
export type AskHistoryItem = Answer & { id: string; question: string; createdAt: string };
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

/** GET /api/public/transcricao/{token}: a página /t/ que vai por e-mail a quem participou (#317). Só a transcrição. */
export type PublicTranscript = { title: string; createdAt: string; durationSec: number; speakers: Speaker[]; segments: Segment[] };

/** GET /api/admin/metrics (só admin). Tempos em segundos; nulos quando não há dados na janela. */
export type AdminMetrics = {
  days: number;
  from: string;
  to: string;
  users: { total: number; newInWindow: number; activeInWindow: number };
  meetings: { created: number; byStatus: Record<string, number>; bySource: Record<string, number>; failuresByErrorCode: Record<string, number>; successRate: number | null };
  processing: { avgSeconds: number | null; p50Seconds: number | null; p95Seconds: number | null; avgAudioMinutes: number | null; queuedJobs: number; oldestQueuedSeconds: number | null };
  usage: { audioMinutes: number; groqAudioSecondsToday: number; groqAudioDailyQuotaSeconds: number };
  /** `byContext` falta em API antiga. */
  feedback: { count: number; avgRating: number | null; byContext?: { context: string | null; count: number; avgRating: number | null }[] };
  /** Lista de espera de sempre; `external` sem os e-mails dos admins. */
  waitlist: { total: number; external: number; lastExternalAt: string | null };
  daily: { date: string; meetingsCreated: number; meetingsDone: number; meetingsFailed: number; newUsers: number }[];
};

/** GET /api/admin/feedback: `text` nulo quando a pessoa só deu a nota. */
export type AdminFeedback = { id: number; userEmail: string; text: string | null; rating: number | null; context: string | null; createdAt: string };

/** Convite do beta (rotas /api/admin/invites). `link` só vem ao criar ou reenviar. */
/** GET /api/admin/waitlist: e-mails da lista de espera, mais recentes primeiro (só admin). */
export type AdminWaitlist = {
  total: number;
  limit: number;
  offset: number;
  entries: AdminWaitlistEntry[];
  /** Inscrições de fora da equipe por origem (até 20), da maior para a menor. */
  bySource: AdminWaitlistSourceCount[];
};
export type AdminWaitlistSourceCount = { source: string; total: number; confirmed: number };
export type AdminWaitlistEntry = {
  id: number;
  email: string;
  /** utm_source, referrer ou "direto"; null em cadastros antigos. */
  source: string | null;
  utmMedium: string | null;
  utmCampaign: string | null;
  /** Host do site de onde a pessoa veio, se veio de outro site. */
  referrer: string | null;
  createdAt: string;
  confirmedAt: string | null;
  /** true quando o e-mail é de um admin (com ou sem +tag). */
  team: boolean;
  /** Status do convite do beta para esse e-mail; null se ainda não foi convidado. */
  inviteStatus: "PENDING" | "USED" | "EXPIRED" | "REVOKED" | null;
  /** Indicações dessa inscrição que já confirmaram o e-mail (sobem a pessoa na fila do beta). */
  referrals: number;
};

export type AdminInvite = {
  id: string;
  email: string;
  status: "PENDING" | "USED" | "EXPIRED" | "REVOKED";
  createdAt: string;
  expiresAt: string;
  sentAt: string | null;
  usedAt: string | null;
  revokedAt: string | null;
  link: string | null;
  /** Origem do cadastro na lista de espera (utm_source, referrer ou "direto"); null se o convite não veio dela. */
  source?: string | null;
};
