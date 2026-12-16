package app.ouvira.api.repository;

import app.ouvira.api.model.WebhookEndpoint;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, Long> {

    /** Chave interna pelo id público (#161). */
    @org.springframework.data.jpa.repository.Query("select x.id from WebhookEndpoint x where x.publicId = :publicId")
    java.util.Optional<Long> findIdByPublicId(@org.springframework.data.repository.query.Param("publicId") java.util.UUID publicId);


    List<WebhookEndpoint> findByOwnerIdOrderByIdAsc(Long ownerId);

    List<WebhookEndpoint> findByOwnerIdAndActiveTrue(Long ownerId);

    Optional<WebhookEndpoint> findByIdAndOwnerId(Long id, Long ownerId);

    long countByOwnerId(Long ownerId);
}
