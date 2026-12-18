package app.ouvira.api.repository;

import app.ouvira.api.model.CalendarSeriesChoice;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CalendarSeriesChoiceRepository extends JpaRepository<CalendarSeriesChoice, CalendarSeriesChoice.Key> {

    List<CalendarSeriesChoice> findByConnectionId(Long connectionId);
}
