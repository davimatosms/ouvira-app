package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, updatable = false)
    private Long meetingId;

    @Column(name = "assignee_text")
    private String assignee;

    @Column(nullable = false)
    private String description;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(nullable = false)
    private boolean done;

    @Column(name = "start_ms")
    private Integer startMs;

    protected Task() {}

    public Task(Long meetingId, String assignee, String description, LocalDate dueDate, Integer startMs) {
        this.meetingId = meetingId;
        this.assignee = assignee;
        this.description = description;
        this.dueDate = dueDate;
        this.startMs = startMs;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getAssignee() { return assignee; }
    public String getDescription() { return description; }
    public LocalDate getDueDate() { return dueDate; }
    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
    public Integer getStartMs() { return startMs; }
}
