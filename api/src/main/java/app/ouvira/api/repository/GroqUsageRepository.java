package app.ouvira.api.repository;

import app.ouvira.api.model.GroqUsage;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Livro de uso da cota da Groq ({@code groq_usage}): uma linha por tipo, período e janela.
 * O tipo {@code STT_TURBO} mora na {@code groq_turbo_usage}, como {@code STT}. */
@Repository
public class GroqUsageRepository {

    private final JdbcClient jdbc;

    public GroqUsageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public GroqUsage find(String kind, String period, OffsetDateTime windowStart) {
        return jdbc.sql(table(kind, """
                        SELECT audio_seconds, requests, tokens, remaining_requests, remaining_tokens
                        FROM groq_usage WHERE kind = :k AND period = :p AND window_start = :w
                        """))
                .param("k", stored(kind)).param("p", period).param("w", windowStart)
                .query((rs, n) -> new GroqUsage(rs.getInt("audio_seconds"), rs.getInt("requests"),
                        rs.getLong("tokens"), nullableLong(rs, "remaining_requests"), nullableLong(rs, "remaining_tokens")))
                .optional().orElse(GroqUsage.EMPTY);
    }

    /** Soma o uso na janela; os valores "remaining" só são trocados quando vierem preenchidos. */
    public void add(String kind, String period, OffsetDateTime windowStart, int audioSeconds, int requests,
                    long tokens, Long remainingRequests, Long remainingTokens) {
        jdbc.sql(table(kind, """
                        INSERT INTO groq_usage (kind, period, window_start, audio_seconds, requests, tokens,
                                                remaining_requests, remaining_tokens)
                        VALUES (:k, :p, :w, :a, :r, :t, :rr, :rt)
                        ON CONFLICT (kind, period, window_start) DO UPDATE SET
                            audio_seconds = groq_usage.audio_seconds + EXCLUDED.audio_seconds,
                            requests = groq_usage.requests + EXCLUDED.requests,
                            tokens = groq_usage.tokens + EXCLUDED.tokens,
                            remaining_requests = COALESCE(EXCLUDED.remaining_requests, groq_usage.remaining_requests),
                            remaining_tokens = COALESCE(EXCLUDED.remaining_tokens, groq_usage.remaining_tokens),
                            updated_at = now()
                        """))
                .param("k", stored(kind)).param("p", period).param("w", windowStart)
                .param("a", audioSeconds).param("r", requests).param("t", tokens)
                .param("rr", remainingRequests, java.sql.Types.BIGINT)
                .param("rt", remainingTokens, java.sql.Types.BIGINT)
                .update();
    }

    private static String table(String kind, String sql) {
        return "STT_TURBO".equals(kind) ? sql.replace("groq_usage", "groq_turbo_usage") : sql;
    }

    private static String stored(String kind) {
        return "STT_TURBO".equals(kind) ? "STT" : kind;
    }

    /** Reuniões ao vivo agora (as abandonadas há mais de 3 horas não contam), para reservar cota a elas. */
    public long countLiveMeetings() {
        Long n = jdbc.sql("SELECT count(*) FROM meeting WHERE status = 'LIVE' AND live_started_at > now() - interval '3 hours'")
                .query(Long.class).single();
        return n == null ? 0 : n;
    }

    private static Long nullableLong(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        long v = rs.getLong(column);
        return rs.wasNull() ? null : v;
    }
}
