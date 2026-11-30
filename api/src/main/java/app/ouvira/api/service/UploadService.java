package app.ouvira.api.service;

import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.exception.InvalidUploadException;
import app.ouvira.api.exception.QuotaExceededException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.UserUsageRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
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

    private final AudioStorage storage;
    private final MeetingRepository meetings;
    private final JobQueueRepository jobs;
    private final UserUsageRepository usage;
    private final QueueService queue;
    private final TransactionTemplate tx;
    private final int monthlyMinutes;

    public UploadService(AudioStorage storage, MeetingRepository meetings, JobQueueRepository jobs,
                         UserUsageRepository usage, QueueService queue, PlatformTransactionManager txManager,
                         @Value("${ouvira.limits.monthly-minutes:600}") int monthlyMinutes) {
        this.storage = storage;
        this.meetings = meetings;
        this.jobs = jobs;
        this.usage = usage;
        this.queue = queue;
        this.tx = new TransactionTemplate(txManager);
        this.monthlyMinutes = monthlyMinutes;
    }

    public QueueResponse upload(long userId, MultipartFile file, String title, String type, String source) {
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
        if (!SOURCES.contains(meetingSource)) {
            throw new InvalidUploadException("Origem inválida. Use \"upload\" ou \"extension\".");
        }
        if (usage.secondsUsed(userId) >= monthlyMinutes * 60L) {
            throw new QuotaExceededException(monthlyMinutes);
        }

        String key;
        try (InputStream in = file.getInputStream()) {
            key = storage.save(in, extension);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            return tx.execute(status -> {
                Meeting meeting = meetings.save(new Meeting(userId, titleOf(title, original), meetingType, meetingSource));
                Job job = jobs.save(new Job(meeting.getId(), key));
                return queue.info(meeting, job);
            });
        } catch (RuntimeException e) {
            storage.delete(key);
            throw e;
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
