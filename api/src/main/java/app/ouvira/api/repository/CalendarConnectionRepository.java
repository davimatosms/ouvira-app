package app.ouvira.api.repository;

import app.ouvira.api.model.CalendarConnection;
import app.ouvira.api.model.CalendarType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CalendarConnectionRepository extends JpaRepository<CalendarConnection, Long> {

    List<CalendarConnection> findByOwnerId(Long ownerId);

    Optional<CalendarConnection> findByOwnerIdAndProvider(Long ownerId, CalendarType provider);

    Optional<CalendarConnection> findByWatchId(String watchId);
}
