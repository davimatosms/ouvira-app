package app.ouvira.api.repository;

import app.ouvira.api.model.TrainingConsentEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingConsentEventRepository extends JpaRepository<TrainingConsentEvent, Long> {
    List<TrainingConsentEvent> findByUserIdOrderByIdAsc(Long userId);
}
