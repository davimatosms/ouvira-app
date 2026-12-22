package app.ouvira.api.service;

import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.repository.JobQueueRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Posição na fila e previsão, somando o áudio dos jobs na frente contra o que resta da cota da Groq. */
@Service
public class QueueService {

    private final JobQueueRepository jobs;
    private final GroqQuotaService quota;
    private final Clock clock;
    private final ZoneId zone;
    private final int defaultAudioSeconds;

    public QueueService(JobQueueRepository jobs, GroqQuotaService quota, Clock clock,
                        @Value("${ouvira.timezone:America/Sao_Paulo}") String zone,
                        @Value("${ouvira.queue.default-audio-seconds:1800}") int defaultAudioSeconds) {
        this.jobs = jobs;
        this.quota = quota;
        this.clock = clock;
        this.zone = ZoneId.of(zone);
        this.defaultAudioSeconds = defaultAudioSeconds;
    }

    public QueueResponse info(Meeting meeting, Job job) {
        long position = Job.PROCESSING.equals(job.getStatus()) ? 1 : jobs.countAhead(job.getId()) + 1;
        return new QueueResponse(meeting.getPublicId(), meeting.getStatus(), position, etaText(job));
    }

    String etaText(Job job) {
        Instant now = clock.instant();
        if (Job.PROCESSING.equals(job.getStatus())) return text(now, now, zone);
        long own = job.getAudioSeconds() == null ? defaultAudioSeconds : job.getAudioSeconds();
        long ahead = jobs.sumAudioSecondsAhead(job.getId(), defaultAudioSeconds);
        // sem ninguém na frente e com prazo dado pela Groq, a espera é o run_after (abaixo), não a nossa estimativa
        Instant eta = ahead == 0 && quota.groqDeadlineStands(job)
                ? now
                : forecast(now, ahead + quota.audioToSend(job, (int) own), quota.remaining());
        Instant released = now.plusSeconds(quota.sttAllBlockedSec());
        if (released.isAfter(eta)) eta = released;
        OffsetDateTime runAfter = job.getRunAfter();
        if (runAfter != null && runAfter.toInstant().isAfter(eta)) eta = runAfter.toInstant();
        return text(now, eta, zone);
    }

    /** Quando o job termina de entrar na cota: agora, numa hora futura de hoje ou nos próximos dias. */
    static Instant forecast(Instant now, long totalSeconds, GroqQuotaService.Remaining r) {
        if (totalSeconds <= r.hourLeft() && totalSeconds <= r.dayLeft()) return now;
        long perHour = Math.max(1, r.perHour());
        long perDay = Math.max(1, r.perDay());
        if (totalSeconds <= r.dayLeft()) {
            long steps = ceilDiv(totalSeconds - r.hourLeft(), perHour);
            return r.nextHour().toInstant().plus(Duration.ofHours(steps - 1));
        }
        long extra = totalSeconds - r.dayLeft();
        long days = ceilDiv(extra, perDay);
        long leftover = extra - (days - 1) * perDay;
        long hours = ceilDiv(leftover, perHour);
        return r.nextDay().toInstant().plus(Duration.ofDays(days - 1)).plus(Duration.ofHours(hours - 1));
    }

    static String text(Instant now, Instant eta, ZoneId zone) {
        long minutes = Duration.between(now, eta).toMinutes();
        if (minutes <= 20) return "em alguns minutos";
        if (minutes <= 90) return "em cerca de 1 hora";
        if (minutes <= 5 * 60) return "em cerca de " + Math.round(minutes / 60.0) + " horas";
        var local = eta.atZone(zone);
        long days = ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), local.toLocalDate());
        int hour = local.getHour();
        if (days <= 0) {
            return hour >= 18 ? "hoje à noite" : hour >= 12 ? "hoje à tarde" : "hoje de manhã";
        }
        if (days == 1) {
            return hour < 9 ? "amanhã cedo" : hour < 12 ? "amanhã de manhã" : hour < 18 ? "amanhã à tarde" : "amanhã à noite";
        }
        return "em " + days + " dias";
    }

    private static long ceilDiv(long a, long b) {
        return Math.max(1, (a + b - 1) / b);
    }
}
