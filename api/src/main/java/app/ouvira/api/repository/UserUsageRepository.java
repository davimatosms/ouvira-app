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
}
