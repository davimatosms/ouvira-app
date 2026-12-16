package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * O plano em vigor da pessoa. {@code source}: PESSOAL, EQUIPE ou null (Grátis). {@code interval} e
 * {@code status} só vêm quando há assinatura. {@code audioNotice} aparece depois de um rebaixamento que
 * encurtou o prazo do áudio guardado.
 */
public record SubscriptionResponse(String plan, String planName, String source, java.util.UUID teamId, String interval,
                                   String status, int seats, int seatsUsed, OffsetDateTime currentPeriodEnd,
                                   boolean cancelAtPeriodEnd, boolean canManage, int monthlyMinutes, int minutesUsed,
                                   int audioRetentionDays, boolean audioReplay, List<String> entitlements,
                                   String audioNotice, String provider) {}
