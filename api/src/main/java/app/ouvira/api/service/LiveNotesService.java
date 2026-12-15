package app.ouvira.api.service;

import app.ouvira.api.dto.LiveNotesEvent;
import app.ouvira.api.dto.LiveNotesLlm;
import app.ouvira.api.provider.LlmClient;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Notas ao vivo, parte 3: a cada ~5 min de transcrição nova, o modelo junta as notas anteriores com o texto novo.
 * No máximo 1 pedido a cada 5 min por reunião e só uma fração pequena da cota diária de tokens; sem cota, as notas
 * param e o resumo do fim continua normal.
 */
@Service
public class LiveNotesService {

    private static final Logger log = LoggerFactory.getLogger(LiveNotesService.class);
    static final long OUTPUT_TOKENS = 600;

    private record State(String status, long transcribedMs, long notesMs, String notesMd, OffsetDateTime notesAt) {}

    private final JdbcTemplate jdbc;
    private final LlmClient llm;
    private final GroqQuotaService quota;
    private final Clock clock;
    private final String template;
    private final String model;
    private final long everyMs;
    private final double maxDayFraction;

    public LiveNotesService(JdbcTemplate jdbc, LlmClient llm, GroqQuotaService quota, Clock clock,
                            @Value("${ouvira.live.notes-model:}") String model,
                            @Value("${ouvira.live.notes-every-ms:300000}") long everyMs,
                            @Value("${ouvira.live.notes-max-day-fraction:0.15}") double maxDayFraction) {
        this.jdbc = jdbc;
        this.llm = llm;
        this.quota = quota;
        this.clock = clock;
        this.model = model;
        this.everyMs = everyMs;
        this.maxDayFraction = maxDayFraction;
        this.template = load();
    }

    /** Atualiza as notas se já houver texto novo suficiente. Devolve true quando atualizou. */
    public boolean maybeUpdate(long meetingId) {
        State s = state(meetingId);
        if (s == null || !LiveMeetingService.LIVE.equals(s.status())) return false;
        if (s.transcribedMs() - s.notesMs() < everyMs) return false;
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (s.notesAt() != null && s.notesAt().plus(Duration.ofMillis(everyMs)).isAfter(now)) return false;
        List<String> lines = jdbc.queryForList("""
                SELECT text FROM segment WHERE meeting_id = ? AND speaker_id IS NULL AND start_ms >= ?
                ORDER BY start_ms, id""", String.class, meetingId, (int) s.notesMs());
        if (lines.isEmpty()) return false;
        String prompt = template.replace("<<NOTAS>>", s.notesMd() == null || s.notesMd().isBlank() ? "(nenhuma)" : s.notesMd())
                .replace("<<TRECHO>>", String.join("\n", lines));
        if (quota.llmDeferUntil(prompt.length() / 4 + OUTPUT_TOKENS, maxDayFraction).isPresent()) {
            log.info("Sem cota de tokens para as notas ao vivo da reunião {}; ficam para o resumo do fim", meetingId);
            return false;
        }
        String notes = llm.structured(prompt, LiveNotesLlm.class, model).notesMd().strip();
        // grava só se a reunião ainda está ao vivo e ninguém atualizou as notas enquanto isso
        return jdbc.update("""
                UPDATE meeting SET live_notes_md = ?, live_notes_ms = ?, live_notes_at = ?
                WHERE id = ? AND status = 'LIVE' AND coalesce(live_notes_ms, 0) = ?""",
                notes, (int) s.transcribedMs(), now, meetingId, (int) s.notesMs()) == 1;
    }

    /** Notas atuais (para o SSE e para a tela), ou null se ainda não há notas. */
    public LiveNotesEvent current(long meetingId) {
        List<LiveNotesEvent> rows = jdbc.query(
                "SELECT live_notes_md, live_notes_at FROM meeting WHERE id = ? AND live_notes_md IS NOT NULL",
                (rs, i) -> new LiveNotesEvent(rs.getString(1), rs.getObject(2, OffsetDateTime.class)), meetingId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private State state(long meetingId) {
        List<State> rows = jdbc.query("""
                SELECT status, coalesce(live_transcribed_ms, 0), coalesce(live_notes_ms, 0), live_notes_md, live_notes_at
                FROM meeting WHERE id = ?""",
                (rs, i) -> new State(rs.getString(1), rs.getLong(2), rs.getLong(3), rs.getString(4),
                        rs.getObject(5, OffsetDateTime.class)), meetingId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static String load() {
        try (InputStream in = LiveNotesService.class.getResourceAsStream("/prompts/notas-ao-vivo.txt")) {
            if (in == null) throw new IllegalStateException("prompts/notas-ao-vivo.txt não encontrado");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
