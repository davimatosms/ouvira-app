package app.ouvira.api.service;

import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.dto.AdminMetricsResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.repository.AdminMetricsRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Junta as agregações do banco nas métricas do beta. Só leitura. */
@Service
public class AdminMetricsService {

    static final int DEFAULT_DAYS = 7;
    static final int MAX_DAYS = 90;

    private final AdminMetricsRepository repo;
    private final GroqQuotaService quota;
    private final AdminAccess admins;
    private final Clock clock;

    public AdminMetricsService(AdminMetricsRepository repo, GroqQuotaService quota, AdminAccess admins, Clock clock) {
        this.repo = repo;
        this.quota = quota;
        this.admins = admins;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdminMetricsResponse metrics(Integer daysParam) {
        int days = daysParam == null ? DEFAULT_DAYS : daysParam;
        if (days < 1 || days > MAX_DAYS) throw new BadRequestException("O período deve ter de 1 a 90 dias.");

        Instant now = clock.instant();
        // a janela começa à 00h UTC de (days - 1) dias atrás, para o gráfico diário fechar com os totais
        LocalDate firstDay = now.atOffset(ZoneOffset.UTC).toLocalDate().minusDays(days - 1L);
        OffsetDateTime since = firstDay.atStartOfDay().atOffset(ZoneOffset.UTC);

        Map<String, Long> byStatus = repo.meetingsByStatus(since);
        long done = byStatus.getOrDefault("DONE", 0L);
        long failed = byStatus.getOrDefault("FAILED", 0L);
        var meetings = new AdminMetricsResponse.Meetings(repo.countMeetings(since), byStatus,
                repo.meetingsBySource(since), repo.failuresByErrorCode(since), successRate(done, failed));

        List<Integer> audio = repo.doneAudioSeconds(since);
        OffsetDateTime oldest = repo.oldestQueuedJob();
        var processing = processing(repo.processingSeconds(since), audio, repo.countQueuedJobs(),
                oldest == null ? null : Math.max(0, Duration.between(oldest.toInstant(), now).toSeconds()));

        var remaining = quota.remaining();
        long perDay = remaining.perDay();
        var usage = new AdminMetricsResponse.Usage(round(audio.stream().mapToLong(Integer::longValue).sum() / 60.0),
                Math.max(0, perDay - remaining.dayLeft()), perDay);

        var users = new AdminMetricsResponse.Users(repo.countUsers(), repo.countNewUsers(since), repo.countActiveUsers(since));
        var feedback = new AdminMetricsResponse.FeedbackStats(repo.countFeedback(since),
                roundOrNull(repo.avgFeedbackRating(since)), repo.feedbackByContext(since));
        var w = repo.waitlist(admins.baseEmails());
        var waitlist = new AdminMetricsResponse.Waitlist(w.total(), w.external(),
                w.lastExternalAt() == null ? null : w.lastExternalAt().toInstant());
        var daily = daily(firstDay, days, repo.meetingsPerDay(since), repo.newUsersPerDay(since));
        return new AdminMetricsResponse(days, since.toInstant(), now, users, meetings, processing, usage, feedback, waitlist, daily);
    }

    static Double successRate(long done, long failed) {
        long finished = done + failed;
        return finished == 0 ? null : round((double) done / finished);
    }

    static AdminMetricsResponse.Processing processing(List<Double> seconds, List<Integer> audioSeconds,
                                                      long queued, Long oldestQueuedSeconds) {
        Double avg = seconds.isEmpty() ? null : round(seconds.stream().mapToDouble(Double::doubleValue).average().orElse(0));
        Double avgAudio = audioSeconds.isEmpty() ? null
                : round(audioSeconds.stream().mapToLong(Integer::longValue).average().orElse(0) / 60.0);
        return new AdminMetricsResponse.Processing(avg, percentile(seconds, 50), percentile(seconds, 95), avgAudio,
                queued, oldestQueuedSeconds);
    }

    /** Percentil por posto mais próximo (nearest-rank); nulo para lista vazia. */
    static Double percentile(List<Double> values, int p) {
        if (values.isEmpty()) return null;
        List<Double> sorted = new ArrayList<>(values);
        sorted.sort(null);
        int rank = (int) Math.ceil(p / 100.0 * sorted.size());
        return round(sorted.get(Math.max(1, rank) - 1));
    }

    /** Uma linha por dia da janela, com zeros nos dias sem movimento. */
    static List<AdminMetricsResponse.Day> daily(LocalDate firstDay, int days, List<AdminMetricsRepository.DayCounts> meetings,
                                                Map<LocalDate, Long> newUsers) {
        Map<LocalDate, AdminMetricsRepository.DayCounts> byDate = new HashMap<>();
        meetings.forEach(m -> byDate.put(m.date(), m));
        List<AdminMetricsResponse.Day> out = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = firstDay.plusDays(i);
            var m = byDate.get(d);
            out.add(new AdminMetricsResponse.Day(d, m == null ? 0 : m.created(), m == null ? 0 : m.done(),
                    m == null ? 0 : m.failed(), newUsers.getOrDefault(d, 0L)));
        }
        return out;
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static Double roundOrNull(Double v) {
        return v == null ? null : round(v);
    }
}
