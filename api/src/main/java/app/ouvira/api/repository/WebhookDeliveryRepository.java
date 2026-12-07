package app.ouvira.api.repository;

import app.ouvira.api.model.WebhookDelivery;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Fila de entregas no Postgres. As consultas com lock precisam rodar dentro de uma transação. */
public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, Long> {

    /** Próxima entrega vencida. Quem já está travada por outro worker é pulada. */
    @Query(value = """
            SELECT * FROM webhook_delivery
            WHERE status = 'PENDING' AND next_try_at <= now()
            ORDER BY id
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<WebhookDelivery> lockNext();

    /** Entregas em PROCESSING há tempo demais (o worker morreu no meio). */
    @Query(value = """
            SELECT * FROM webhook_delivery
            WHERE status = 'PROCESSING' AND locked_at < :cutoff
            ORDER BY id
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<WebhookDelivery> lockStuck(@Param("cutoff") OffsetDateTime cutoff);

    List<WebhookDelivery> findTop50ByEndpointIdOrderByIdDesc(Long endpointId);

    @Modifying
    @Query("delete from WebhookDelivery d where d.createdAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") OffsetDateTime cutoff);
}
