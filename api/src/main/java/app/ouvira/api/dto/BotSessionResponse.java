package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Sessão do robô. {@code status} é o efetivo: PROCESSANDO vira CONCLUIDO quando a reunião fica pronta.
 * {@code sharedWithOther}: outra pessoa do Ouvira tem o robô na mesma reunião e o relatório vem dela.
 */
public record BotSessionResponse(UUID id, String platform, String platformLabel, String title, OffsetDateTime startsAt,
                                 String status, String detail, UUID meetingId, boolean manual, boolean sharedWithOther,
                                 OffsetDateTime joinedAt, OffsetDateTime leftAt, List<Entry> timeline) {

    public record Entry(String status, OffsetDateTime at, String detail) {}
}
