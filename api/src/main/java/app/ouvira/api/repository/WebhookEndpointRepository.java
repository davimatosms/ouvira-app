package app.ouvira.api.repository;

import app.ouvira.api.model.WebhookEndpoint;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, Long> {

    List<WebhookEndpoint> findByOwnerIdOrderByIdAsc(Long ownerId);

    List<WebhookEndpoint> findByOwnerIdAndActiveTrue(Long ownerId);

    Optional<WebhookEndpoint> findByIdAndOwnerId(Long id, Long ownerId);

    long countByOwnerId(Long ownerId);
}
