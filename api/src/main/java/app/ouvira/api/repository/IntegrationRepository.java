package app.ouvira.api.repository;

import app.ouvira.api.model.Integration;
import app.ouvira.api.model.IntegrationType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationRepository extends JpaRepository<Integration, Long> {

    List<Integration> findByOwnerId(Long ownerId);

    Optional<Integration> findByOwnerIdAndType(Long ownerId, IntegrationType type);

    void deleteByOwnerIdAndType(Long ownerId, IntegrationType type);
}
