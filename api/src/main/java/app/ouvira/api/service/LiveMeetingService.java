package app.ouvira.api.service;

import app.ouvira.api.provider.TranscriptsForgotten;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import app.ouvira.api.dto.LiveMeetingResponse;
import app.ouvira.api.dto.LiveNotesEvent;
import app.ouvira.api.dto.LiveViewResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.InvalidUploadException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.PaymentRequiredException;
import app.ouvira.api.exception.QuotaExceededException;
import app.ouvira.api.model.Entitlement;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingErrorCode;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Reunião ao vivo (notas ao vivo, parte 1): nasce com status {@code LIVE}, recebe o áudio em trechos numerados que
 * vão sendo emendados num arquivo só e, no "Parar", vira um job normal com o arquivo inteiro, como um upload.
 * Os trechos do {@code MediaRecorder} não decodificam sozinhos (só o primeiro tem cabeçalho), por isso a ordem importa.
 */
@Service
public class LiveMeetingService {

    public static final String LIVE = "LIVE";
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(LiveMeetingService.class);
    static final String EXTENSION = "webm";

    private record LiveRow(String status, String audioKey, int lastSeq, java.util.UUID publicId) {}

    private final JdbcTemplate jdbc;
    private final AudioStorage storage;
    private final AudioConverter converter;
    private final MeetingRepository meetings;
    private final JobQueueRepository jobs;
    private final UsageService usage;
    private final QueueService queue;
    private final PlanService plans;
    private final LiveTranscriptionService transcription;
    private final LiveNotesService notes;
    private final TransactionTemplate tx;
    private final long maxChunkBytes;
    private final long maxTotalBytes;
    private final int dailyMinutes;

    public LiveMeetingService(JdbcTemplate jdbc, AudioStorage storage, AudioConverter converter,
                              MeetingRepository meetings, JobQueueRepository jobs, UsageService usage,
                              QueueService queue, PlanService plans, LiveTranscriptionService transcription,
                              LiveNotesService notes, PlatformTransactionManager txManager,
                              @Value("${ouvira.live.max-chunk-bytes:2097152}") long maxChunkBytes,
                              @Value("${ouvira.live.max-total-bytes:524288000}") long maxTotalBytes,
                              @Value("${ouvira.limits.daily-minutes-per-user:120}") int dailyMinutes) {
        this.jdbc = jdbc;
        this.storage = storage;
        this.converter = converter;
        this.meetings = meetings;
        this.jobs = jobs;
        this.usage = usage;
        this.queue = queue;
        this.plans = plans;
        this.transcription = transcription;
        this.notes = notes;
        this.tx = new TransactionTemplate(txManager);
        this.maxChunkBytes = maxChunkBytes;
        this.maxTotalBytes = maxTotalBytes;
        this.dailyMinutes = dailyMinutes;
    }

    private ApplicationEventPublisher events = event -> {};

    @Autowired
    void setEvents(ApplicationEventPublisher events) {
        this.events = events;
    }

    public LiveMeetingResponse start(long userId, String title) {
        return start(userId, title, null);
    }

    /** {@code type} segue as regras do upload: vazio vira {@code geral}; fora da lista, 400 (#179). */
    public LiveMeetingResponse start(long userId, String title, String type) {
        String meetingType = type == null || type.isBlank() ? "geral" : type.trim().toLowerCase(java.util.Locale.ROOT);
        if (!UploadService.TYPES.contains(meetingType)) {
            throw new InvalidUploadException("Tipo de reunião inválido.");
        }
        // A extensão chama isto sempre que começa a gravar, e segue gravando mesmo se a resposta for 402 ou cota cheia.
        jdbc.update("UPDATE app_user SET extension_recording_at = now() WHERE id = ?", userId);
        if (!plans.has(userId, Entitlement.LIVE_NOTES)) {
            throw new PaymentRequiredException("Notas ao vivo são dos planos pagos.");
        }
        int monthlyMinutes = plans.monthlyMinutes(userId);
        if (usage.secondsUsedThisMonth(userId) >= monthlyMinutes * 60L) {
            throw new QuotaExceededException(monthlyMinutes);
        }
        String key;
        try {
            key = storage.save(new ByteArrayInputStream(new byte[0]), EXTENSION);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            java.util.UUID id = jdbc.queryForObject("""
                    INSERT INTO meeting (owner_id, title, type, source, status, live_started_at, live_last_chunk_at,
                                         live_audio_key, live_last_seq)
                    VALUES (?, ?, ?, 'extension', 'LIVE', now(), now(), ?, -1) RETURNING public_id
                    """, java.util.UUID.class, userId, titleOf(title), meetingType, key);
            return new LiveMeetingResponse(id, LIVE, 0);
        } catch (RuntimeException e) {
            storage.delete(key);
            throw e;
        }
    }

    /** Emenda o trecho {@code seq} no arquivo. Trecho já recebido é ignorado (o cliente pode reenviar sem medo). */
    public LiveMeetingResponse chunk(long userId, long meetingId, MultipartFile file, int seq, long startMs) {
        if (file == null || file.isEmpty()) {
            throw new InvalidUploadException("Envie o trecho de áudio.");
        }
        if (file.getSize() > maxChunkBytes) {
            throw new InvalidUploadException("O trecho passa do limite de " + (maxChunkBytes / (1024 * 1024)) + " MB.");
        }
        if (seq < 0 || startMs < 0) {
            throw new InvalidUploadException("Número ou início do trecho inválido.");
        }
        LiveMeetingResponse response = tx.execute(status -> {
            LiveRow row = lockLive(userId, meetingId);
            if (seq <= row.lastSeq()) {
                return new LiveMeetingResponse(row.publicId(), LIVE, row.lastSeq() + 1);
            }
            if (seq != row.lastSeq() + 1) {
                throw new ConflictException("Trecho fora de ordem: a API espera o trecho " + (row.lastSeq() + 1) + ".");
            }
            Path path = storage.resolve(row.audioKey());
            try {
                if (Files.size(path) + file.getSize() > maxTotalBytes) {
                    throw new InvalidUploadException("A gravação passou do limite de " + (maxTotalBytes / (1024 * 1024)) + " MB.");
                }
                jdbc.update("""
                        UPDATE meeting SET live_last_seq = ?, live_audio_ms = greatest(coalesce(live_audio_ms, 0), ?),
                                           live_last_chunk_at = now() WHERE id = ?""",
                        seq, (int) Math.min(startMs, Integer.MAX_VALUE), meetingId);
                try (InputStream in = file.getInputStream();
                     OutputStream out = Files.newOutputStream(path, StandardOpenOption.APPEND)) {
                    in.transferTo(out);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return new LiveMeetingResponse(row.publicId(), LIVE, seq + 1);
        });
        transcription.onChunk(meetingId);
        return response;
    }

    /**
     * Sinal de vida da extensão enquanto a gravação está pausada (#180): só adia o fechamento por abandono
     * ({@link #closeAbandoned}), sem mexer no áudio.
     */
    public LiveMeetingResponse ping(long userId, long meetingId) {
        return tx.execute(status -> {
            LiveRow row = lockLive(userId, meetingId);
            jdbc.update("UPDATE meeting SET live_last_chunk_at = now() WHERE id = ?", meetingId);
            return new LiveMeetingResponse(row.publicId(), LIVE, row.lastSeq() + 1);
        });
    }

    /**
     * Descarta a reunião ao vivo e o áudio parcial (#180). A extensão chama quando o ao vivo falhou e ela já
     * enviou a gravação inteira do jeito antigo, para não ficarem duas reuniões. Só vale enquanto está ao vivo.
     */
    public void discard(long userId, long meetingId) {
        String key = tx.execute(status -> {
            LiveRow row = lockLive(userId, meetingId);
            jdbc.update("DELETE FROM meeting WHERE id = ?", meetingId);
            return row.audioKey();
        });
        storage.delete(key);
        events.publishEvent(new TranscriptsForgotten(meetingId));
    }

    /** "Parar": a reunião sai de {@code LIVE} e entra na fila com o arquivo inteiro, como um upload. */
    public QueueResponse stop(long userId, long meetingId) {
        return stop(userId, meetingId, null);
    }

    /** Fecha a reunião ao vivo; {@code speakersJson} é a linha do tempo de quem falou, já limpa, ou null (#470). */
    public QueueResponse stop(long userId, long meetingId, String speakersJson) {
        return tx.execute(status -> {
            LiveRow row = lockLive(userId, meetingId);
            if (row.lastSeq() < 0) {
                throw new ConflictException("Nenhum áudio foi recebido nesta reunião.");
            }
            Integer duration = measure(row.audioKey());
            usage.lockQuota(userId); // um envio ao mesmo tempo não passa do limite do dia junto (#523)
            long todaySec = usage.secondsEnqueuedToday(userId);
            if (todaySec + (duration == null ? 0 : duration) > dailyMinutes * 60L
                    || (duration == null && todaySec >= dailyMinutes * 60L)) {
                throw QuotaExceededException.daily(dailyMinutes);
            }
            jdbc.update("UPDATE meeting SET status = 'QUEUED', live_audio_key = NULL, speakers_json = coalesce(CAST(? AS text), speakers_json) WHERE id = ?",
                    speakersJson, meetingId);
            Meeting meeting = meetings.findById(meetingId).orElseThrow();
            Job newJob = new Job(meetingId, row.audioKey());
            newJob.setAudioSeconds(duration);
            return queue.info(meeting, jobs.save(newJob));
        });
    }

    /** Estado da reunião ao vivo, para a tela abrir no meio dela: trechos já transcritos e notas. */
    public LiveViewResponse view(long userId, long meetingId) {
        List<Object[]> rows = jdbc.query("""
                SELECT status, coalesce(live_last_seq, -1), coalesce(live_transcribed_ms, 0), public_id FROM meeting
                WHERE id = ? AND owner_id = ?""",
                (rs, i) -> new Object[] {rs.getString(1), rs.getInt(2), rs.getLong(3), rs.getObject(4, java.util.UUID.class)},
                meetingId, userId);
        if (rows.isEmpty()) {
            throw new NotFoundException("Reunião não encontrada.");
        }
        Object[] r = rows.get(0);
        if (!LIVE.equals(r[0])) {
            throw new ConflictException("Esta reunião não está ao vivo.");
        }
        LiveNotesEvent n = notes.current(meetingId);
        return new LiveViewResponse((java.util.UUID) r[3], LIVE, (int) r[1] + 1, (long) r[2], n == null ? null : n.notesMd(),
                n == null ? null : n.updatedAt(), transcription.segmentsAfter(meetingId, 0), transcription.paused());
    }

    /**
     * Fecha reuniões ao vivo sem trecho novo há {@code idleMinutes} (aba fechada, internet caiu): com áudio, entram na
     * fila como no "Parar"; se passar da cota do dia, ficam com falha e o áudio guardado para reprocessar; sem nenhum
     * trecho, são apagadas. Devolve quantas fechou.
     */
    public int closeAbandoned(int idleMinutes) {
        List<long[]> idle = jdbc.query("""
                SELECT id, owner_id, coalesce(live_last_seq, -1) FROM meeting
                WHERE status = 'LIVE' AND coalesce(live_last_chunk_at, live_started_at) < now() - make_interval(mins => ?)""",
                (rs, i) -> new long[] {rs.getLong(1), rs.getLong(2), rs.getLong(3)}, idleMinutes);
        int closed = 0;
        for (long[] m : idle) {
            try {
                if (m[2] < 0) {
                    discard(m[1], m[0]);
                } else {
                    try {
                        stop(m[1], m[0]);
                    } catch (QuotaExceededException e) {
                        failOverQuota(m[1], m[0], e.getMessage());
                    }
                }
                closed++;
            } catch (RuntimeException e) {
                LOG.warn("Não foi possível fechar a reunião ao vivo {}: {}", m[0], e.getMessage());
            }
        }
        return closed;
    }

    /** O áudio fica num job com falha, para a pessoa reprocessar quando a cota do dia voltar. */
    private void failOverQuota(long userId, long meetingId, String message) {
        tx.executeWithoutResult(status -> {
            LiveRow row = lockLive(userId, meetingId);
            jdbc.update("UPDATE meeting SET status = ?, error = ?, error_code = ?, live_audio_key = NULL WHERE id = ?",
                    Meeting.FAILED, message, MeetingErrorCode.QUOTA_EXCEEDED.name(), meetingId);
            Job failed = new Job(meetingId, row.audioKey());
            failed.setStatus(Job.FAILED);
            failed.setError(message);
            jobs.save(failed);
        });
    }

    /** Trava a linha da reunião (os trechos chegam em paralelo) e confere dona e status. */
    private LiveRow lockLive(long userId, long meetingId) {
        List<LiveRow> rows = jdbc.query("""
                SELECT status, live_audio_key, coalesce(live_last_seq, -1), public_id FROM meeting
                WHERE id = ? AND owner_id = ? FOR UPDATE
                """, (rs, i) -> new LiveRow(rs.getString(1), rs.getString(2), rs.getInt(3),
                        rs.getObject(4, java.util.UUID.class)), meetingId, userId);
        if (rows.isEmpty()) {
            throw new NotFoundException("Reunião não encontrada.");
        }
        LiveRow row = rows.get(0);
        if (!LIVE.equals(row.status()) || row.audioKey() == null) {
            throw new ConflictException("Esta reunião não está ao vivo.");
        }
        return row;
    }

    private Integer measure(String key) {
        try {
            int sec = converter.durationSec(storage.resolve(key));
            return sec > 0 ? sec : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String titleOf(String title) {
        if (title == null || title.isBlank()) {
            return "Reunião ao vivo";
        }
        String t = title.trim();
        return t.length() > 200 ? t.substring(0, 200) : t;
    }
}
