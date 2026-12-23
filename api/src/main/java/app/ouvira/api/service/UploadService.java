package app.ouvira.api.service;

import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.exception.InvalidUploadException;
import app.ouvira.api.exception.QuotaExceededException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UploadService {

    static final Set<String> EXTENSIONS = Set.of("mp3", "m4a", "wav", "webm", "ogg", "mp4");
    static final Set<String> MIME_TYPES = Set.of(
            "audio/mpeg", "audio/mp3", "audio/mp4", "audio/x-m4a", "audio/m4a", "audio/aac",
            "audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave",
            "audio/webm", "video/webm", "audio/ogg", "application/ogg", "video/mp4");
    static final Set<String> TYPES = Set.of("geral", "daily", "1:1", "entrevista", "aula", "cliente");
    static final Set<String> SOURCES = Set.of("upload", "extension");
    static final Set<String> BOT_SOURCES = Set.of("bot_meet", "bot_teams");

    private final AudioStorage storage;
    private final MeetingRepository meetings;
    private final JobQueueRepository jobs;
    private final UsageService usage;
    private final AudioConverter converter;
    private final QueueService queue;
    private final TransactionTemplate tx;
    private final PlanService plans;
    private final BotReservations robot;
    private final int dailyMinutes;

    public UploadService(AudioStorage storage, MeetingRepository meetings, JobQueueRepository jobs,
                         UsageService usage, QueueService queue, PlatformTransactionManager txManager,
                         AudioConverter converter,
                         PlanService plans, BotReservations robot,
                         @Value("${ouvira.limits.daily-minutes-per-user:120}") int dailyMinutes) {
        this.storage = storage;
        this.meetings = meetings;
        this.jobs = jobs;
        this.usage = usage;
        this.queue = queue;
        this.tx = new TransactionTemplate(txManager);
        this.converter = converter;
        this.plans = plans;
        this.robot = robot;
        this.dailyMinutes = dailyMinutes;
    }

    public QueueResponse upload(long userId, MultipartFile file, String title, String type, String source) {
        return upload(userId, file, title, type, source, null);
    }

    /** Upload com a linha do tempo de quem falou, já limpa ({@link MeetSpeakers#fromClient}), ou null (#470). */
    public QueueResponse upload(long userId, MultipartFile file, String title, String type, String source, String speakersJson) {
        return doUpload(userId, file, title, type, source, SOURCES, speakersJson, true);
    }

    /**
     * Áudio gravado pelo robô (rota interna), com a origem "bot_meet" ou "bot_teams": mesma fila e pipeline do upload,
     * sem recusar por cota. O saldo é conferido antes de o robô entrar, e a gravação já é limitada a ele
     * ({@link BotService}); recusar aqui apagaria uma reunião que a pessoa já esperou.
     */
    public QueueResponse uploadFromBot(long userId, MultipartFile file, String title, String source) {
        return doUpload(userId, file, title, "geral", source, BOT_SOURCES, null, false);
    }

    private QueueResponse doUpload(long userId, MultipartFile file, String title, String type, String source, Set<String> allowedSources,
                                   String speakersJson, boolean enforceQuota) {
        if (file == null || file.isEmpty()) {
            throw new InvalidUploadException("Envie um arquivo de áudio.");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String extension = extensionOf(original);
        if (!EXTENSIONS.contains(extension)) {
            throw new InvalidUploadException("Formato não suportado. Use mp3, m4a, wav, webm, ogg ou mp4.");
        }
        if (!MIME_TYPES.contains(mimeOf(file.getContentType()))) {
            throw new InvalidUploadException("O arquivo enviado não parece ser um áudio válido.");
        }
        String meetingType = blank(type) ? "geral" : type.trim().toLowerCase(Locale.ROOT);
        if (!TYPES.contains(meetingType)) {
            throw new InvalidUploadException("Tipo de reunião inválido.");
        }
        String meetingSource = blank(source) ? "upload" : source.trim().toLowerCase(Locale.ROOT);
        if (!allowedSources.contains(meetingSource)) {
            throw new InvalidUploadException("Origem inválida. Use \"upload\" ou \"extension\".");
        }
        int monthlyMinutes = plans.monthlyMinutes(userId);
        if (enforceQuota && usage.secondsUsedThisMonth(userId) >= monthlyMinutes * 60L) {
            throw new QuotaExceededException(monthlyMinutes);
        }

        String key;
        try (InputStream in = file.getInputStream()) {
            key = storage.save(in, extension);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Integer duration = measure(key);
        try {
            return tx.execute(status -> {
                if (enforceQuota) checkQuota(userId, duration, monthlyMinutes);
                Meeting draft = new Meeting(userId, titleOf(title, original), meetingType, meetingSource);
                draft.setSpeakersJson(speakersJson);
                Meeting meeting = meetings.save(draft);
                Job newJob = new Job(meeting.getId(), key);
                newJob.setAudioSeconds(duration);
                Job job = jobs.save(newJob);
                return queue.info(meeting, job);
            });
        } catch (RuntimeException e) {
            storage.delete(key);
            throw e;
        }
    }

    /**
     * Dentro da transação que cria o job, com o saldo travado: o próximo envio já enxerga este. Se algo falhar, o
     * rollback desfaz tudo e não sobra reserva.
     */
    private void checkQuota(long userId, Integer duration, int monthlyMinutes) {
        usage.lockQuota(userId);
        int sec = duration == null ? 0 : duration;
        long month = usage.secondsCommittedThisMonth(userId) + robot.seconds(userId, null, session -> true);
        if (over(month, sec, monthlyMinutes, duration == null)) {
            throw new QuotaExceededException(monthlyMinutes);
        }
        OffsetDateTime now = OffsetDateTime.now();
        long today = usage.secondsEnqueuedToday(userId)
                + robot.seconds(userId, null, session -> usage.sameDay(session.getStartsAt(), now));
        if (over(today, sec, dailyMinutes, duration == null)) {
            throw QuotaExceededException.daily(dailyMinutes);
        }
    }

    /** Sem duração medida, só recusa quem já está no limite. */
    private static boolean over(long spent, int sec, int limitMinutes, boolean unknown) {
        return spent + sec > limitMinutes * 60L || (unknown && spent >= limitMinutes * 60L);
    }

    /** Duração do áudio guardado; null se não for possível medir (o worker tenta de novo depois). */
    private Integer measure(String key) {
        try {
            int sec = converter.durationSec(storage.resolve(key));
            return sec > 0 ? sec : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String titleOf(String title, String filename) {
        String t = blank(title) ? filename.replaceFirst("\\.[^.]*$", "") : title.trim();
        if (t.isBlank()) t = "Reunião sem título";
        return t.length() > 200 ? t.substring(0, 200) : t;
    }

    private static String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String mimeOf(String contentType) {
        if (contentType == null) return "";
        int semi = contentType.indexOf(';');
        return (semi < 0 ? contentType : contentType.substring(0, semi)).trim().toLowerCase(Locale.ROOT);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
