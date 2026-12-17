package app.ouvira.api.repository;

import app.ouvira.api.model.CalendarEvent;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long> {

    @Query("select e.id from CalendarEvent e where e.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") java.util.UUID publicId);

    Optional<CalendarEvent> findByConnectionIdAndExternalId(Long connectionId, String externalId);

    Optional<CalendarEvent> findByIdAndOwnerId(Long id, Long ownerId);

    List<CalendarEvent> findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(Long ownerId, OffsetDateTime after);

    List<CalendarEvent> findByConnectionId(Long connectionId);

    List<CalendarEvent> findByConnectionIdAndSeriesKey(Long connectionId, String seriesKey);

    /** Eventos que ainda não terminaram e começam até {@code until}: candidatos a ganhar uma sessão do robô. */
    List<CalendarEvent> findByEndsAtAfterAndStartsAtBefore(OffsetDateTime after, OffsetDateTime until);

    @Modifying
    @Query("delete from CalendarEvent e where e.connectionId = :connectionId and e.endsAt > :from")
    int deleteFutureOfConnection(@Param("connectionId") Long connectionId, @Param("from") OffsetDateTime from);
}
