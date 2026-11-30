package app.ouvira.api.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Uso mensal em {@code app_user}: só lê e soma segundos (o schema da tabela é do login). */
@Repository
public class UserUsageRepository {

    private final JdbcClient jdbc;

    public UserUsageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long secondsUsed(long userId) {
        return jdbc.sql("SELECT monthly_seconds_used FROM app_user WHERE id = :id")
                .param("id", userId)
                .query(Long.class)
                .optional()
                .orElse(0L);
    }

    public void addSeconds(long userId, int seconds) {
        jdbc.sql("UPDATE app_user SET monthly_seconds_used = monthly_seconds_used + :s WHERE id = :id")
                .param("s", seconds)
                .param("id", userId)
                .update();
    }

    /** Zera o mês se {@code usage_month} for anterior ao mês informado (primeiro dia do mês). */
    public void resetIfNewMonth(long userId, java.time.LocalDate monthStart) {
        jdbc.sql("UPDATE app_user SET monthly_seconds_used = 0, usage_month = :m WHERE id = :id AND usage_month < :m")
                .param("m", monthStart)
                .param("id", userId)
                .update();
    }

    /** Soma a duração dos jobs do usuário criados desde {@code since}. */
    public long secondsEnqueuedSince(long userId, java.time.OffsetDateTime since) {
        return jdbc.sql("""
                        SELECT COALESCE(SUM(j.audio_seconds), 0) FROM job j
                        JOIN meeting m ON m.id = j.meeting_id
                        WHERE m.owner_id = :u AND j.created_at >= :since
                        """)
                .param("u", userId)
                .param("since", since)
                .query(Long.class)
                .single();
    }
}
