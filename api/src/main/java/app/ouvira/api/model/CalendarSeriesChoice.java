package app.ouvira.api.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Escolha do robô para uma reunião que se repete (#422). Vale para todas as datas da série, inclusive as futuras. */
@Entity
@Table(name = "calendar_series_choice")
@IdClass(CalendarSeriesChoice.Key.class)
public class CalendarSeriesChoice {

    @Id
    @Column(name = "connection_id")
    private Long connectionId;

    @Id
    @Column(name = "series_key")
    private String seriesKey;

    @Column(name = "auto_join", nullable = false)
    private boolean autoJoin;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected CalendarSeriesChoice() {}

    public CalendarSeriesChoice(Long connectionId, String seriesKey, boolean autoJoin) {
        this.connectionId = connectionId;
        this.seriesKey = seriesKey;
        this.autoJoin = autoJoin;
    }

    public Long getConnectionId() { return connectionId; }
    public String getSeriesKey() { return seriesKey; }
    public boolean isAutoJoin() { return autoJoin; }
    public void setAutoJoin(boolean autoJoin) { this.autoJoin = autoJoin; this.updatedAt = OffsetDateTime.now(); }

    public static class Key implements Serializable {
        private Long connectionId;
        private String seriesKey;

        public Key() {}
        public Key(Long connectionId, String seriesKey) { this.connectionId = connectionId; this.seriesKey = seriesKey; }

        @Override public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(connectionId, k.connectionId) && Objects.equals(seriesKey, k.seriesKey);
        }
        @Override public int hashCode() { return Objects.hash(connectionId, seriesKey); }
    }
}
