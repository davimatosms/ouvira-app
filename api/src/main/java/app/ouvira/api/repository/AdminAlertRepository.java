package app.ouvira.api.repository;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Última vez que cada alerta do admin saiu, para não repetir dentro da janela mesmo depois de reiniciar a API. */
@Repository
public class AdminAlertRepository {

    private final JdbcTemplate jdbc;

    public AdminAlertRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Marca o alerta como enviado agora se ele nunca saiu ou se a última vez foi há pelo menos {@code window}.
     * É uma operação só no banco (atômica). Devolve true se o alerta deve sair.
     */
    public boolean markIfDue(String key, Instant now, Duration window) {
        return !jdbc.queryForList("""
                INSERT INTO admin_alert (alert_key, last_sent_at) VALUES (?, ?)
                ON CONFLICT (alert_key) DO UPDATE SET last_sent_at = EXCLUDED.last_sent_at
                WHERE admin_alert.last_sent_at <= ?
                RETURNING alert_key
                """, String.class, key, Timestamp.from(now), Timestamp.from(now.minus(window))).isEmpty();
    }
}
