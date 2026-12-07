package app.ouvira.api.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Eventos do gateway já tratados: o Stripe reenvia, e cada evento só vale uma vez. */
@Repository
public class BillingEventRepository {

    private final JdbcClient jdbc;

    public BillingEventRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Registra o evento; {@code false} se já estava registrado (então não processar de novo). */
    public boolean register(String provider, String externalId, String type) {
        return jdbc.sql("""
                INSERT INTO billing_event (provider, external_id, type) VALUES (:p, :e, :t)
                ON CONFLICT (provider, external_id) DO NOTHING
                """).param("p", provider).param("e", externalId).param("t", type).update() > 0;
    }
}
