package app.ouvira.api.model;

import java.util.UUID;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id que sai na API (#161): aleatório, para não revelar quantos registros existem. A chave interna segue {@code id}. */
    @Column(name = "public_id", nullable = false, updatable = false, unique = true)
    private UUID publicId = UUID.randomUUID();

    @Column(nullable = false, unique = true)
    private String email;

    private String name;

    @Column(name = "google_sub", unique = true)
    private String googleSub;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    /** Versão da sessão (#174). Só o banco escreve (TokenVersions.bump), para um save antigo não desfazer a troca. */
    @Column(name = "token_version", nullable = false, insertable = false, updatable = false)
    private int tokenVersion;

    @Column(name = "monthly_seconds_used", nullable = false)
    private int monthlySecondsUsed;

    @Column(name = "notify_email", nullable = false)
    private boolean notifyEmail = true;

    @Column(name = "training_consent_at")
    private Instant trainingConsentAt;

    @Column(name = "training_consent_version")
    private String trainingConsentVersion;
    @Column(name = "recap_email", nullable = false)
    private boolean recapEmail = true;

    @Column(name = "weekly_email", nullable = false)
    private boolean weeklyEmail = true;

    @Column(name = "weekly_sent_at")
    private Instant weeklySentAt;

    @Column(name = "audio_shortened_at")
    private Instant audioShortenedAt;

    @Column(name = "onboarded_at")
    private Instant onboardedAt;

    /**
     * Quando o app abriu sozinho a pergunta de feedback; nulo = ainda não abriu. Só {@code claimFeedbackPrompt} grava:
     * sem {@code updatable = false}, um save de quem leu a pessoa antes apagaria a marca e a pergunta abriria de novo.
     */
    @Column(name = "feedback_prompted_at", updatable = false)
    private Instant feedbackPromptedAt;

    protected AppUser() {}

    public Instant getOnboardedAt() { return onboardedAt; }
    public void setOnboardedAt(Instant at) { this.onboardedAt = at; }

    public Instant getFeedbackPromptedAt() { return feedbackPromptedAt; }

    public Instant getAudioShortenedAt() { return audioShortenedAt; }
    public void setAudioShortenedAt(Instant at) { this.audioShortenedAt = at; }

    public AppUser(String email) {
        this.email = email;
    }

    public UUID getPublicId() { return publicId; }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public String getGoogleSub() { return googleSub; }
    public String getAvatarUrl() { return avatarUrl; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public int getTokenVersion() { return tokenVersion; }
    public int getMonthlySecondsUsed() { return monthlySecondsUsed; }

    public Instant getTrainingConsentAt() { return trainingConsentAt; }
    public String getTrainingConsentVersion() { return trainingConsentVersion; }

    public boolean hasTrainingConsent() { return trainingConsentAt != null; }

    public void acceptTraining(Instant at, String version) {
        this.trainingConsentAt = at;
        this.trainingConsentVersion = version;
    }

    public void revokeTraining() {
        this.trainingConsentAt = null;
        this.trainingConsentVersion = null;
    }

    public boolean isNotifyEmail() { return notifyEmail; }
    public void setNotifyEmail(boolean notifyEmail) { this.notifyEmail = notifyEmail; }
    public boolean isRecapEmail() { return recapEmail; }
    public void setRecapEmail(boolean recapEmail) { this.recapEmail = recapEmail; }
    public boolean isWeeklyEmail() { return weeklyEmail; }
    public void setWeeklyEmail(boolean weeklyEmail) { this.weeklyEmail = weeklyEmail; }
    public Instant getWeeklySentAt() { return weeklySentAt; }
    public void setWeeklySentAt(Instant weeklySentAt) { this.weeklySentAt = weeklySentAt; }
    public void setName(String name) { this.name = name; }
    public void setGoogleSub(String googleSub) { this.googleSub = googleSub; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public void setLastLoginAt(Instant lastLoginAt) { this.lastLoginAt = lastLoginAt; }
}
