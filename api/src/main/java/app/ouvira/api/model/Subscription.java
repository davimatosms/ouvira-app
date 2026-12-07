package app.ouvira.api.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/** Assinatura de uma pessoa (Pro) ou de uma equipe (Equipe e Empresa, por licença). */
@Entity
@Table(name = "subscription")
public class Subscription {

    public static final String USER = "USER";
    public static final String TEAM = "TEAM";
    public static final String INCOMPLETA = "incompleta";
    public static final String ATIVA = "ativa";
    public static final String EM_ATRASO = "em_atraso";
    public static final String CANCELADA = "cancelada";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_type", nullable = false, updatable = false)
    private String ownerType;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Plan plan;

    @Column(name = "billing_interval", nullable = false)
    private String billingInterval;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private int seats = 1;

    @Column(nullable = false)
    private String provider;

    @Column(name = "stripe_customer_id")
    private String stripeCustomerId;

    @Column(name = "stripe_subscription_id")
    private String stripeSubscriptionId;

    @Column(name = "cancel_at_period_end", nullable = false)
    private boolean cancelAtPeriodEnd;

    @Column(name = "current_period_end")
    private OffsetDateTime currentPeriodEnd;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    protected Subscription() {}

    public Subscription(String ownerType, Long ownerId, Plan plan, BillingInterval interval, String status, int seats,
                        String provider) {
        this.ownerType = ownerType;
        this.ownerId = ownerId;
        this.plan = plan;
        this.billingInterval = interval.value();
        this.status = status;
        this.seats = seats;
        this.provider = provider;
    }

    public Long getId() { return id; }
    public String getOwnerType() { return ownerType; }
    public Long getOwnerId() { return ownerId; }
    public Plan getPlan() { return plan; }
    public void setPlan(Plan plan) { this.plan = plan; }
    public BillingInterval getInterval() { return BillingInterval.parse(billingInterval); }
    public void setInterval(BillingInterval interval) { this.billingInterval = interval.value(); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getSeats() { return seats; }
    public void setSeats(int seats) { this.seats = seats; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getStripeCustomerId() { return stripeCustomerId; }
    public void setStripeCustomerId(String id) { this.stripeCustomerId = id; }
    public String getStripeSubscriptionId() { return stripeSubscriptionId; }
    public void setStripeSubscriptionId(String id) { this.stripeSubscriptionId = id; }
    public boolean isCancelAtPeriodEnd() { return cancelAtPeriodEnd; }
    public void setCancelAtPeriodEnd(boolean v) { this.cancelAtPeriodEnd = v; }
    public OffsetDateTime getCurrentPeriodEnd() { return currentPeriodEnd; }
    public void setCurrentPeriodEnd(OffsetDateTime at) { this.currentPeriodEnd = at; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void touch(OffsetDateTime now) { this.updatedAt = now; }

    public boolean isTeam() { return TEAM.equals(ownerType); }

    /** Dá direito ao plano: paga ou em atraso (o Stripe ainda tenta cobrar; só vira "cancelada" no fim). */
    public boolean grantsPlan() { return ATIVA.equals(status) || EM_ATRASO.equals(status); }
}
