package app.ouvira.api.model;

import app.ouvira.api.dto.MeetingSentiment;
import app.ouvira.api.dto.MeetingSummary;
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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "topics_json", nullable = false, columnDefinition = "jsonb")
    private List<MeetingSummary.Topic> topics = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "open_questions_json", nullable = false, columnDefinition = "jsonb")
    private List<String> openQuestions = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sentiment_json", columnDefinition = "jsonb")
    private MeetingSentiment sentiment;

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
    public List<MeetingSummary.Topic> getTopics() { return topics; }
    public List<String> getOpenQuestions() { return openQuestions; }
    public String getModel() { return model; }
    public MeetingSentiment getSentiment() { return sentiment; }
    public void setSentiment(MeetingSentiment sentiment) { this.sentiment = sentiment; }

    public void replace(String summaryMd, List<String> decisions, List<MeetingSummary.Topic> topics,
                        List<String> openQuestions, String model) {
        replace(summaryMd, decisions, model);
        this.topics = topics == null ? new ArrayList<>() : new ArrayList<>(topics);
        this.openQuestions = openQuestions == null ? new ArrayList<>() : new ArrayList<>(openQuestions);
    }

    public void replace(String summaryMd, List<String> decisions, String model) {
        this.summaryMd = summaryMd;
        this.decisions = decisions == null ? new ArrayList<>() : new ArrayList<>(decisions);
        this.model = model;
    }
}
