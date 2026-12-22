package app.ouvira.api.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Métricas do beta para o admin (GET /api/admin/metrics). Datas em UTC. */
public record AdminMetricsResponse(int days, Instant from, Instant to, Users users, Meetings meetings,
                                   Processing processing, Usage usage, FeedbackStats feedback, Waitlist waitlist,
                                   List<Day> daily) {

    public record Users(long total, long newInWindow, long activeInWindow) {}

    /** {@code successRate}: DONE / (DONE + FAILED), de 0 a 1; nulo se nenhuma reunião terminou. */
    public record Meetings(long created, Map<String, Long> byStatus, Map<String, Long> bySource,
                           Map<String, Long> failuresByErrorCode, Double successRate) {}

    /** Tempos em segundos (do início do job até ficar pronto); nulos sem reuniões prontas na janela. */
    public record Processing(Double avgSeconds, Double p50Seconds, Double p95Seconds, Double avgAudioMinutes,
                             long queuedJobs, Long oldestQueuedSeconds) {}

    /** {@code groqAudioSecondsToday} e {@code groqAudioDailyQuotaSeconds}: o uso do dia (UTC) e a cota diária. */
    public record Usage(double audioMinutes, long groqAudioSecondsToday, long groqAudioDailyQuotaSeconds) {}

    /** {@code byContext}: por tela, com mais respostas primeiro. */
    public record FeedbackStats(long count, Double avgRating, List<FeedbackByContext> byContext) {}

    /** {@code context} nulo: feedback antigo sem tela; {@code extensao}: todas as versões da extensão juntas. */
    public record FeedbackByContext(String context, long count, Double avgRating) {}

    /**
     * Lista de espera, de sempre (não só da janela). {@code external}: sem os e-mails dos admins
     * (nem as variações com "+algo"); {@code lastExternalAt}: último cadastro externo, nulo se não houver.
     */
    public record Waitlist(long total, long external, Instant lastExternalAt) {}

    public record Day(LocalDate date, long meetingsCreated, long meetingsDone, long meetingsFailed, long newUsers) {}
}
