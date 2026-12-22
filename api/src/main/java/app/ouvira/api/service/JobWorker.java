package app.ouvira.api.service;

import app.ouvira.api.exception.LlmRateLimitException;
import app.ouvira.api.exception.PermanentJobException;
import app.ouvira.api.exception.RateLimitedException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingErrorCode;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Worker da fila no Postgres. Um job por vez (o {@code @Scheduled} é sequencial).
 * O job é reivindicado com {@code FOR UPDATE SKIP LOCKED} numa transação curta; o pipeline roda fora dela.
 */
@Service
public class JobWorker {

    private static final Logger log = LoggerFactory.getLogger(JobWorker.class);

    static final int MAX_ATTEMPTS = 3;
    static final String GENERIC_ERROR = "Não foi possível processar esta reunião. Tente reprocessar.";

    private final JobQueueRepository jobs;
    private final MeetingRepository meetings;
    private final MeetingPipeline pipeline;
    private final GroqQuotaService quota;
    private final AdminAlertService alerts;
    private final WebhookService webhooks;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final boolean enabled;
    private final Duration stuckAfter;

    public JobWorker(JobQueueRepository jobs, MeetingRepository meetings, MeetingPipeline pipeline,
                     PlatformTransactionManager txManager, GroqQuotaService quota, AdminAlertService alerts, WebhookService webhooks,
                     Clock clock,
                     @Value("${ouvira.worker.enabled:true}") boolean enabled,
                     @Value("${ouvira.worker.stuck-minutes:30}") long stuckMinutes) {
        this.jobs = jobs;
        this.meetings = meetings;
        this.pipeline = pipeline;
        this.quota = quota;
        this.alerts = alerts;
        this.webhooks = webhooks;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
        this.enabled = enabled;
        this.stuckAfter = Duration.ofMinutes(stuckMinutes);
    }

    @Scheduled(fixedDelayString = "${ouvira.worker.poll-ms:3000}")
    public void poll() {
        if (!enabled) return;
        try {
            recoverStuck();
            claim().ifPresent(this::process);
        } catch (RuntimeException e) {
            log.error("Falha no ciclo do worker", e);
        }
    }

    /** Jobs com lock antigo (worker caiu no meio) voltam para a fila, ou falham se as tentativas acabaram. */
    void recoverStuck() {
        List<Job> failed = new ArrayList<>();
        tx.executeWithoutResult(status -> {
            for (Job job : jobs.lockStuck(OffsetDateTime.now().minus(stuckAfter))) {
                log.warn("Job {} travado; recuperando", job.getId());
                if (retryOrFail(job, "Processamento travado (lock expirou).", MeetingErrorCode.INTERNAL, false)) {
                    failed.add(job);
                }
            }
        });
        failed.forEach(job -> alertFailed(job, MeetingErrorCode.INTERNAL, job.getError()));
    }

    /** Pega o próximo job: PROCESSING, lock e uma tentativa a mais. */
    Optional<Job> claim() {
        return tx.execute(status -> jobs.lockNext().filter(job -> !deferIfQuotaFull(job)).map(job -> {
            job.setStatus(Job.PROCESSING);
            job.setLockedAt(OffsetDateTime.now());
            job.setAttempts(job.getAttempts() + 1);
            job.setStep("PREPARE");
            meetings.findById(job.getMeetingId()).ifPresent(m -> {
                m.setStatus(Meeting.PROCESSING);
                m.setStep("PREPARE");
                m.setProgress(0);
                m.setError(null);
                m.setErrorCode(null);
            });
            return jobs.save(job);
        }));
    }

    /**
     * Se o custo estimado não cabe na janela atual da Groq, o job continua QUEUED com {@code run_after}
     * no início da próxima janela, sem gastar tentativa. Devolve true quando adiou.
     */
    private boolean deferIfQuotaFull(Job job) {
        Optional<OffsetDateTime> until = quota.deferUntil(job);
        if (until.isEmpty()) {
            jobs.save(job); // guarda a duração medida
            return false;
        }
        log.info("Job {} adiado até {}: cota da Groq cheia", job.getId(), until.get());
        job.setRunAfter(until.get());
        jobs.save(job);
        return true;
    }

    void process(Job job) {
        long id = job.getId();
        // logs do job levam o id dele (no lugar do id da requisição HTTP)
        MDC.put("requestId", "job-" + id);
        MDC.put("jobId", String.valueOf(id));
        MDC.put("meetingId", String.valueOf(job.getMeetingId()));
        try {
            run(job);
        } finally {
            MDC.remove("requestId");
            MDC.remove("jobId");
            MDC.remove("meetingId");
        }
    }

    private void run(Job job) {
        long id = job.getId();
        try {
            pipeline.run(job);
            quota.forget(id);
            log.info("Job {} concluído", id);
        } catch (PermanentJobException e) {
            log.warn("Job {} falhou sem nova tentativa: {}", id, e.getMessage());
            failure(id, e.getMessage(), e.getCode(), true);
        } catch (RateLimitedException e) {
            long wait = e.getPendingAudioSec() > 0
                    ? quota.sttRefused(id, e.getPendingAudioSec(), e.getRetryAfterSec())
                    : e.getRetryAfterSec();
            log.warn("Job {} reagendado: cota do fornecedor esgotada ({} s)", id, wait);
            reschedule(id, wait);
        } catch (LlmRateLimitException e) {
            log.warn("Job {} falhou: limite da Groq no resumo", id);
            failure(id, e.getMessage(), MeetingErrorCode.QUOTA_EXCEEDED, false);
        } catch (Exception e) {
            log.error("Job {} falhou na etapa {}", id, job.getStep(), e);
            failure(id, String.valueOf(e.getMessage()), MeetingErrorCode.forStep(job.getStep()), false);
        }
    }

    /** Cota do fornecedor: volta para a fila para depois de {@code seconds}, sem gastar uma tentativa. */
    private void reschedule(long jobId, long seconds) {
        tx.executeWithoutResult(status -> jobs.findById(jobId).ifPresent(job -> {
            job.setStatus(Job.QUEUED);
            job.setLockedAt(null);
            job.setAttempts(Math.max(0, job.getAttempts() - 1));
            job.setRunAfter(OffsetDateTime.now(clock).plusSeconds(Math.max(seconds, 1)));
            jobs.save(job);
            meetings.findById(job.getMeetingId()).ifPresent(m -> {
                m.setStatus(Meeting.QUEUED);
                m.setStep(null);
                m.setProgress(0);
                m.setError(null);
                m.setErrorCode(null);
            });
        }));
    }

    private void failure(long jobId, String message, MeetingErrorCode code, boolean permanent) {
        Job failed = tx.execute(status -> jobs.findById(jobId)
                .filter(job -> retryOrFail(job, message, code, permanent))
                .orElse(null));
        if (failed != null) {
            quota.forget(jobId);
            alertFailed(failed, code, message);
        }
    }

    /** Alerta ao admin quando o job falha de vez. Deduplicado por código de erro (uma vez por janela). */
    private void alertFailed(Job job, MeetingErrorCode code, String message) {
        meetings.findById(job.getMeetingId()).ifPresent(m -> webhooks.meetingFailed(m.getOwnerId(), job.getMeetingId(), code.name()));
        // Arquivo ilegível é erro de quem enviou, não do sistema: avisa a pessoa (webhook) mas não acorda o admin.
        if (code == MeetingErrorCode.AUDIO_INVALID) return;
        alerts.alert("job-failed:" + code,
                "Job falhou: " + code,
                "O job " + job.getId() + " (reunião " + job.getMeetingId() + ") falhou de vez com " + code
                        + " depois de " + job.getAttempts() + " tentativa(s).\n\nDetalhe técnico: " + message
                        + "\n\nOutras falhas com o mesmo código na janela de deduplicação não geram novo e-mail; veja os logs.");
    }

    /**
     * Até 3 tentativas, com espera crescente (1 min, 2 min); depois FAILED, mantendo o áudio para reprocessar.
     * Devolve true quando desistiu (FAILED).
     */
    private boolean retryOrFail(Job job, String message, MeetingErrorCode code, boolean permanent) {
        String technical = message != null && message.length() > 1000 ? message.substring(0, 1000) : message;
        job.setError(technical);
        job.setLockedAt(null);
        boolean giveUp = permanent || job.getAttempts() >= MAX_ATTEMPTS;
        if (giveUp) {
            job.setStatus(Job.FAILED);
        } else {
            job.setStatus(Job.QUEUED);
            job.setRunAfter(OffsetDateTime.now().plusMinutes(job.getAttempts()));
        }
        jobs.save(job);
        meetings.findById(job.getMeetingId()).ifPresent(m -> {
            m.setStatus(giveUp ? Meeting.FAILED : Meeting.QUEUED);
            m.setStep(null);
            m.setProgress(0);
            m.setError(giveUp ? (permanent ? message : GENERIC_ERROR) : null);
            m.setErrorCode(giveUp ? code : null);
        });
        return giveUp;
    }
}
