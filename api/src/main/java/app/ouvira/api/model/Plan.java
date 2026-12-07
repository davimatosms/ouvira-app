package app.ouvira.api.model;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Catálogo de planos (preço por usuário por mês, em centavos de real). Minutos e retenção do áudio ficam na
 * configuração ({@code PlanCatalog}), para ajustar sem recompilar.
 */
public enum Plan {
    FREE("Grátis", 0, 0, 1, EnumSet.noneOf(Entitlement.class)),
    PRO("Pro", 3900, 2900, 1, EnumSet.of(Entitlement.AUDIO_REPLAY, Entitlement.BOT, Entitlement.LIVE_NOTES,
            Entitlement.ASK_EMAIL, Entitlement.INTEGRATIONS_FULL)),
    EQUIPE("Equipe", 5900, 4500, 3, EnumSet.of(Entitlement.AUDIO_REPLAY, Entitlement.BOT, Entitlement.LIVE_NOTES,
            Entitlement.ASK_EMAIL, Entitlement.INTEGRATIONS_FULL, Entitlement.CRM, Entitlement.WORKSPACE)),
    EMPRESA("Empresa", 8900, 6900, 10, EnumSet.allOf(Entitlement.class));

    private final String displayName;
    private final int monthlyCents;
    private final int annualCents;
    private final int minSeats;
    private final Set<Entitlement> entitlements;

    Plan(String displayName, int monthlyCents, int annualCents, int minSeats, Set<Entitlement> entitlements) {
        this.displayName = displayName;
        this.monthlyCents = monthlyCents;
        this.annualCents = annualCents;
        this.minSeats = minSeats;
        this.entitlements = entitlements;
    }

    public String displayName() { return displayName; }
    /** Por usuário, pagando mês a mês. */
    public int monthlyCents() { return monthlyCents; }
    /** Por usuário por mês, pagando o ano. */
    public int annualCents() { return annualCents; }
    public int minSeats() { return minSeats; }
    public Set<Entitlement> entitlements() { return Set.copyOf(entitlements); }
    public boolean has(Entitlement e) { return entitlements.contains(e); }
    public boolean isPaid() { return this != FREE; }
    /** Equipe e Empresa são vendidas por licença e pertencem a uma equipe. */
    public boolean isTeamPlan() { return this == EQUIPE || this == EMPRESA; }

    public int priceCents(BillingInterval interval) {
        return interval == BillingInterval.ANUAL ? annualCents : monthlyCents;
    }

    /** Ordem de força: Grátis < Pro < Equipe < Empresa. */
    public boolean atLeast(Plan other) { return ordinal() >= other.ordinal(); }

    public static Plan parse(String text) {
        if (text == null) return null;
        try {
            return valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
