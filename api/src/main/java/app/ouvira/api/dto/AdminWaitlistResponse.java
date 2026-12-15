package app.ouvira.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Uma página da lista de espera para o admin (GET /api/admin/waitlist), mais recentes primeiro. Datas em UTC.
 * {@code team}: e-mail de um admin, com ou sem "+algo" (cadastro de teste). {@code inviteStatus}: estado do convite
 * do beta (PENDING, USED, EXPIRED, REVOKED) ou nulo se a pessoa ainda não foi convidada.
 */
public record AdminWaitlistResponse(long total, int limit, int offset, List<Entry> entries) {

    public record Entry(long id, String email, String source, Instant createdAt, Instant confirmedAt, boolean team,
                        String inviteStatus) {}
}
