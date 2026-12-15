package app.ouvira.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Uma página da lista de espera para o admin (GET /api/admin/waitlist), mais recentes primeiro. Datas em UTC.
 * {@code team}: e-mail de um admin, com ou sem "+algo" (cadastro de teste). {@code inviteStatus}: estado do convite
 * do beta (PENDING, USED, EXPIRED, REVOKED) ou nulo se a pessoa ainda não foi convidada.
 * {@code referrer}: só o host do site de onde a pessoa veio. {@code bySource}: inscrições de fora da equipe por origem.
 * {@code referrals}: indicações da inscrição que já confirmaram o e-mail (contam para subir na fila do beta).
 */
public record AdminWaitlistResponse(long total, int limit, int offset, List<Entry> entries, List<SourceCount> bySource) {

    public record Entry(long id, String email, String source, String utmMedium, String utmCampaign, String referrer,
                        Instant createdAt, Instant confirmedAt, boolean team, String inviteStatus,
                        long referrals) {}

    public record SourceCount(String source, long total, long confirmed) {}
}
