package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "bot_settings")
public class BotSettings {

    public static final String DEFAULT_NAME = "Ouvira Notetaker";

    @Id
    @Column(name = "owner_id")
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AutoJoinRule rule = AutoJoinRule.TODAS;

    @Column(name = "bot_name", nullable = false)
    private String botName = DEFAULT_NAME;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected BotSettings() {}

    public BotSettings(Long ownerId) {
        this.ownerId = ownerId;
    }

    public Long getOwnerId() { return ownerId; }
    public AutoJoinRule getRule() { return rule; }
    public String getBotName() { return botName; }

    public void update(AutoJoinRule rule, String botName) {
        if (rule != null) this.rule = rule;
        if (botName != null && !botName.isBlank()) this.botName = botName.trim();
        this.updatedAt = OffsetDateTime.now();
    }
}
