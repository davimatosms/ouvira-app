package app.ouvira.api.service;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.PaymentRequiredException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Entitlement;
import app.ouvira.api.model.Plan;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Áudio guardado na conta de quem gravou: tocar, apagar, vencer pela retenção e sumir com a conta.
 * Só o dono acessa; reunião de outra pessoa responde 404, como no resto da API.
 */
@Service
public class AudioService {

    private static final Logger log = LoggerFactory.getLogger(AudioService.class);

    /** O arquivo e os metadados para servir o áudio. */
    public record AudioFile(Path path, String contentType, long sizeBytes) {}

    private final MeetingRepository meetings;
    private final JobQueueRepository jobs;
    private final AudioStorage storage;
    private final Clock clock;
    private final MeetingAccess access;
    private final PlanService plans;
    private final AppUserRepository users;

    public AudioService(MeetingRepository meetings, JobQueueRepository jobs, AudioStorage storage, Clock clock,
                        MeetingAccess access, PlanService plans, AppUserRepository users) {
        this.access = access;
        this.plans = plans;
        this.users = users;
        this.meetings = meetings;
        this.jobs = jobs;
        this.storage = storage;
        this.clock = clock;
    }

    /** Content-Type pela extensão da chave guardada. */
    public static String contentTypeOf(String key) {
        String ext = key == null || !key.contains(".") ? "" : key.substring(key.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "ogg", "opus" -> "audio/ogg";
            case "mp3" -> "audio/mpeg";
            case "m4a", "mp4" -> "audio/mp4";
            case "wav" -> "audio/wav";
            case "webm" -> "audio/webm";
            default -> "application/octet-stream";
        };
    }

    @Transactional(readOnly = true)
    public AudioFile open(long userId, long meetingId) {
        Meeting meeting = access.requireAudioAccess(userId, meetingId);
        if (!playbackAllowed(userId)) throw new PaymentRequiredException(PlanService.audioLockedMessage());
        if (!meeting.hasAudio(OffsetDateTime.now(clock)) || !storage.exists(meeting.getAudioPath())) {
            throw new NotFoundException("O áudio desta reunião não está mais disponível.");
        }
        String type = meeting.getAudioContentType() != null ? meeting.getAudioContentType()
                : contentTypeOf(meeting.getAudioPath());
        long size = meeting.getAudioSizeBytes() != null ? meeting.getAudioSizeBytes() : 0;
        return new AudioFile(storage.resolve(meeting.getAudioPath()), type, size);
    }

    /** Ouvir de novo é recurso dos planos pagos. Apagar o áudio nunca depende do plano. */
    public boolean playbackAllowed(long userId) {
        return plans.has(userId, Entitlement.AUDIO_REPLAY);
    }

    /**
     * Ajusta o prazo dos áudios guardados ao plano atual. Pagos: no mínimo 1 ano a partir da gravação. Rebaixamento
     * para o Grátis: o prazo encurta a partir de agora (7 dias) e a pessoa vê o aviso em "Meu plano".
     */
    @Transactional
    public void applyPlanRetention(long userId) {
        Plan plan = plans.planOf(userId);
        int days = plans.audioRetentionDays(plan);
        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean shortened = false;
        for (Meeting meeting : meetings.findByOwnerIdAndAudioPathIsNotNull(userId)) {
            OffsetDateTime current = meeting.getAudioExpiresAt();
            if (plan.isPaid()) {
                OffsetDateTime base = meeting.getCreatedAt() != null ? meeting.getCreatedAt() : now;
                OffsetDateTime target = base.plusDays(days);
                if (current == null || target.isAfter(current)) meeting.setAudioExpiresAt(target);
            } else {
                OffsetDateTime target = now.plusDays(days);
                if (current == null || current.isAfter(target)) {
                    meeting.setAudioExpiresAt(target);
                    shortened = true;
                }
            }
        }
        AppUser user = users.findById(userId).orElse(null);
        if (user == null) return;
        if (shortened) user.setAudioShortenedAt(now.toInstant());
        else if (plan.isPaid()) user.setAudioShortenedAt(null);
    }

    /** Apaga só o áudio; transcrição, resumo e tarefas continuam. Sem áudio, também responde 404. */
    @Transactional
    public void delete(long userId, long meetingId) {
        Meeting meeting = access.requireAudioAccess(userId, meetingId);
        if (meeting.getAudioPath() == null) {
            throw new NotFoundException("Esta reunião não tem áudio guardado.");
        }
        storage.delete(meeting.getAudioPath());
        meeting.clearAudio();
    }

    /** Todo dia de madrugada: apaga os áudios cujo prazo de retenção venceu (a transcrição fica). */
    @Scheduled(cron = "${ouvira.audio.purge-cron:0 30 3 * * *}")
    public void scheduledPurge() {
        try {
            purgeExpired();
        } catch (RuntimeException e) {
            log.error("Falha ao apagar os áudios vencidos", e);
        }
    }

    @Transactional
    public int purgeExpired() {
        List<Meeting> expired = meetings.findByAudioPathIsNotNullAndAudioExpiresAtBefore(OffsetDateTime.now(clock));
        for (Meeting meeting : expired) {
            storage.delete(meeting.getAudioPath());
            meeting.clearAudio();
        }
        if (!expired.isEmpty()) log.info("{} áudio(s) vencido(s) apagado(s)", expired.size());
        return expired.size();
    }

    /** Exclusão de conta: apaga do disco todos os áudios da pessoa (as linhas saem por cascata no banco). */
    @Transactional
    public void deleteAllOf(long userId) {
        for (Meeting meeting : meetings.findByOwnerIdAndAudioPathIsNotNull(userId)) {
            storage.delete(meeting.getAudioPath());
            meeting.clearAudio();
        }
        for (Job job : jobs.findWithAudioByOwner(userId)) {
            storage.delete(job.getAudioPath());
            job.setAudioPath(null);
        }
    }
}
