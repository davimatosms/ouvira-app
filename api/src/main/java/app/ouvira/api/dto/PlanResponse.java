package app.ouvira.api.dto;

import java.util.List;

/** Um plano do catálogo. Preços em centavos de real, por usuário por mês. */
public record PlanResponse(String code, String name, int priceMonthlyCents, int priceAnnualCents, int minSeats,
                           int monthlyMinutes, int audioRetentionDays, boolean audioReplay,
                           List<String> entitlements) {}
