package app.ouvira.api.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "summary")
public class Summary {

    @Id
    @Column(name = "meeting_id")
    private Long meetingId;

    @Column(name = "summary_md", nullable = false)
    private String summaryMd;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "decisions_json", nullable = false, columnDefinition = "jsonb")
    private List<String> decisions = new ArrayList<>();

    private String model;

    protected Summary() {}

    public Summary(Long meetingId, String summaryMd, List<String> decisions, String model) {
        this.meetingId = meetingId;
        this.summaryMd = summaryMd;
        this.decisions = decisions == null ? new ArrayList<>() : new ArrayList<>(decisions);
        this.model = model;
    }

    public Long getMeetingId() { return meetingId; }
    public String getSummaryMd() { return summaryMd; }
    public void setSummaryMd(String summaryMd) { this.summaryMd = summaryMd; }
    public List<String> getDecisions() { return decisions; }
    public String getModel() { return model; }

    public void replace(String summaryMd, List<String> decisions, String model) {
        this.summaryMd = summaryMd;
        this.decisions = decisions == null ? new ArrayList<>() : new ArrayList<>(decisions);
        this.model = model;
    }
}
