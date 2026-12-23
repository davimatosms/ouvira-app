package app.ouvira.api.service;

import app.ouvira.api.dto.LiveSegmentEvent;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.provider.SpeechToText;
import app.ouvira.api.provider.SttScope;
import app.ouvira.api.provider.Transcript;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Notas ao vivo, parte 2: transcreve a reunião enquanto ela acontece. A cada ~2 min de áudio novo, recorta a janela
 * {@code [t − 2 s, t]}, manda para o {@link SpeechToText} e grava os trechos sem falante. No fim, o pipeline só
 * transcreve o que sobrou e dá os falantes pelo áudio inteiro. Sem cota da Groq, a reunião segue gravando e a
 * transcrição fica toda para o fim, sem erro para a pessoa.
 */
@Service
public class LiveTranscriptionService {

    private static final Logger log = LoggerFactory.getLogger(LiveTranscriptionService.class);

    static final long OVERLAP_MS = 2000;
    /** O que já foi transcrito ao vivo: os trechos (sem falante) e até onde eles cobrem o áudio. */
    public record Live(List<Transcript.Segment> segments, long coveredMs) {}

    private record State(String status, String audioKey, long audioMs, long transcribedMs, OffsetDateTime transcribedAt) {}

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final AudioStorage storage;
    private final AudioConverter converter;
    private final SpeechToText speechToText;
    private final GroqQuotaService quota;
    private final LiveNotesService notes;
    private final Clock clock;
    private final long everyMs;
    private final boolean enabled;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "live-transcription");
        t.setDaemon(true);
        return t;
    });

    public LiveTranscriptionService(JdbcTemplate jdbc, PlatformTransactionManager txManager, AudioStorage storage,
                                    AudioConverter converter, SpeechToText speechToText, GroqQuotaService quota,
                                    LiveNotesService notes, Clock clock,
                                    @Value("${ouvira.live.transcribe-every-ms:120000}") long everyMs,
                                    @Value("${ouvira.live.transcribe-enabled:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
        this.storage = storage;
        this.converter = converter;
        this.speechToText = speechToText;
        this.quota = quota;
        this.notes = notes;
        this.clock = clock;
        this.everyMs = everyMs;
        this.enabled = enabled;
    }

    /** Chamado depois de cada trecho recebido; o trabalho roda numa fila só, fora da requisição. */
    public void onChunk(long meetingId) {
        if (!enabled) return;
        executor.execute(() -> {
            try {
                transcribePending(meetingId);
            } catch (RuntimeException e) {
                // a gravação nunca para por causa da transcrição ao vivo; o que faltar o pipeline faz no fim
                log.warn("Transcrição ao vivo da reunião {} falhou: {}", meetingId, e.getMessage());
            }
            try {
                notes.maybeUpdate(meetingId);
            } catch (RuntimeException e) {
                log.warn("Notas ao vivo da reunião {} falharam: {}", meetingId, e.getMessage());
            }
        });
    }

    /** Transcreve o áudio novo, se já houver o bastante. Devolve quantos trechos novos gravou. */
    public int transcribePending(long meetingId) {
        State s = state(meetingId);
        if (s == null || !LiveMeetingService.LIVE.equals(s.status()) || s.audioKey() == null) return 0;
        long to = s.audioMs();
        if (to - s.transcribedMs() < everyMs) return 0;
        if (s.transcribedAt() != null
                && s.transcribedAt().plusNanos(everyMs * 1_000_000).isAfter(OffsetDateTime.now(clock))) return 0;
        long from = Math.max(0, s.transcribedMs() - OVERLAP_MS);
        int seconds = (int) Math.ceil((to - from) / 1000.0);
        if (!quota.liveAllowed(seconds)) {
            log.info("Sem cota da Groq para a transcrição ao vivo da reunião {}; fica para o fim", meetingId);
            return 0;
        }
        // marcado antes de chamar: se a Groq falhar, a próxima tentativa também espera o intervalo inteiro
        jdbc.update("UPDATE meeting SET live_transcribed_at = ? WHERE id = ?", OffsetDateTime.now(clock), meetingId);
        List<Transcript.Segment> fresh = SttScope.live(meetingId,
                () -> window(storage.resolve(s.audioKey()), from, to, s.transcribedMs()));
        Integer saved = tx.execute(status -> {
            // grava só se a reunião ainda está ao vivo e ninguém transcreveu este pedaço enquanto isso
            int locked = jdbc.queryForList("""
                    SELECT id FROM meeting WHERE id = ? AND status = 'LIVE' AND coalesce(live_transcribed_ms, 0) = ?
                    FOR UPDATE""", Long.class, meetingId, s.transcribedMs()).size();
            if (locked == 0) return 0;
            for (Transcript.Segment seg : fresh) {
                jdbc.update("INSERT INTO segment (meeting_id, speaker_id, start_ms, end_ms, text) VALUES (?, NULL, ?, ?, ?)",
                        meetingId, (int) seg.startMs(), (int) seg.endMs(), seg.text().trim());
            }
            jdbc.update("UPDATE meeting SET live_transcribed_ms = ?, live_transcribed_at = ? WHERE id = ?",
                    (int) to, OffsetDateTime.now(clock), meetingId);
            return fresh.size();
        });
        return saved == null ? 0 : saved;
    }

    /** Sem cota para o próximo bloco: a tela avisa que o texto completo sai no fim. */
    public boolean paused() {
        return !quota.liveAllowed((int) ((everyMs + OVERLAP_MS) / 1000));
    }

    /**
     * Transcreve {@code [fromMs, toMs]} e devolve os trechos no tempo do áudio inteiro, sem os que caem antes de
     * {@code keepFromMs} (a sobreposição de 2 s com a janela anterior, decidida pelo meio do trecho).
     */
    public List<Transcript.Segment> window(Path audio, long fromMs, long toMs, long keepFromMs) {
        Path tmp = null;
        try {
            tmp = Files.createTempDirectory("ouvira-live-");
            Path piece = converter.cut(audio, fromMs, toMs, tmp);
            Transcript t = speechToText.transcribe(piece, "pt");
            long length = toMs - fromMs;
            List<Transcript.Segment> out = new ArrayList<>();
            for (Transcript.Segment seg : t.segments()) {
                if (seg.startMs() >= length || seg.text() == null || seg.text().isBlank()) continue;
                long start = fromMs + seg.startMs();
                long end = Math.min(toMs, fromMs + seg.endMs());
                if ((start + end) / 2 < keepFromMs) continue;
                out.add(new Transcript.Segment(start, end, seg.text().trim(), seg.shift(fromMs).words()));
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteTree(tmp);
        }
    }

    /**
     * Para o pipeline: o que já foi transcrito ao vivo, ou null se a reunião não tem transcrição ao vivo
     * (ou já foi processada: depois disso todo trecho tem falante).
     */
    public Live liveTranscript(long meetingId) {
        List<Long> covered = jdbc.queryForList(
                "SELECT live_transcribed_ms FROM meeting WHERE id = ? AND live_transcribed_ms > 0", Long.class, meetingId);
        if (covered.isEmpty()) return null;
        Integer withSpeaker = jdbc.queryForObject(
                "SELECT count(*) FROM segment WHERE meeting_id = ? AND speaker_id IS NOT NULL", Integer.class, meetingId);
        if (withSpeaker != null && withSpeaker > 0) return null;
        List<Transcript.Segment> segments = jdbc.query(
                "SELECT start_ms, end_ms, text FROM segment WHERE meeting_id = ? ORDER BY start_ms, id",
                (rs, i) -> new Transcript.Segment(rs.getInt(1), rs.getInt(2), rs.getString(3)), meetingId);
        return segments.isEmpty() ? null : new Live(segments, covered.get(0));
    }

    /** Para o SSE: trechos ao vivo gravados depois de {@code afterId}. */
    public List<LiveSegmentEvent> segmentsAfter(long meetingId, long afterId) {
        return jdbc.query("""
                SELECT id, start_ms, end_ms, text FROM segment
                WHERE meeting_id = ? AND id > ? AND speaker_id IS NULL ORDER BY id""",
                (rs, i) -> new LiveSegmentEvent(rs.getLong(1), rs.getInt(2), rs.getInt(3), rs.getString(4)),
                meetingId, afterId);
    }

    private State state(long meetingId) {
        List<State> rows = jdbc.query("""
                SELECT status, live_audio_key, coalesce(live_audio_ms, 0), coalesce(live_transcribed_ms, 0), live_transcribed_at
                FROM meeting WHERE id = ?""",
                (rs, i) -> new State(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4),
                        rs.getObject(5, OffsetDateTime.class)), meetingId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static void deleteTree(Path dir) {
        if (dir == null) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // melhor esforço
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
