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

    /**
     * Trava o saldo desta pessoa até o fim da transação: conferir e reservar (criar o job) vira uma coisa só (#523).
     * Trava consultiva, para não bloquear a linha dela nem quem aponta para ela.
     */
    public void lockQuota(long userId) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended('quota:' || :id, 0))")
                .param("id", userId)
                .query((rs, i) -> 0)
                .single();
    }

    /** Uso do mês mais o que ainda está na fila, num comando só para o worker não passar no meio. */
    public long secondsCommitted(long userId) {
        return jdbc.sql("""
                        SELECT u.monthly_seconds_used + COALESCE((SELECT SUM(j.audio_seconds) FROM job j
                               JOIN meeting m ON m.id = j.meeting_id
                               WHERE m.owner_id = u.id AND j.status NOT IN ('DONE', 'FAILED')), 0)
                        FROM app_user u WHERE u.id = :id
                        """)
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

    /** Soma a duração dos jobs do usuário criados desde {@code since}, inclusive os de reuniões que ele apagou. */
    public long secondsEnqueuedSince(long userId, java.time.OffsetDateTime since) {
        return jdbc.sql("""
                        SELECT COALESCE((SELECT SUM(j.audio_seconds) FROM job j
                                         JOIN meeting m ON m.id = j.meeting_id
                                         WHERE m.owner_id = :u AND j.created_at >= :since), 0)
                             + COALESCE((SELECT SUM(d.audio_seconds) FROM deleted_usage d
                                         WHERE d.owner_id = :u AND d.job_created_at >= :since), 0)
                        """)
                .param("u", userId)
                .param("since", since)
                .query(Long.class)
                .single();
    }
}
