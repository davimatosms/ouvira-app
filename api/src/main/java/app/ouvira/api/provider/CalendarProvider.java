package app.ouvira.api.provider;

import app.ouvira.api.model.CalendarType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Fornecedor de agenda (Google Calendar, Outlook). Só leitura: o Ouvira nunca cria nem altera eventos. */
public interface CalendarProvider {

    /** Tokens do OAuth. {@code refreshToken} pode ser null quando o fornecedor não devolve de novo. */
    record Tokens(String accessToken, String refreshToken, Instant expiresAt, String scopes, String accountEmail) {}

    record Attendee(String email, String name, boolean self) {}

    /**
     * Evento já normalizado. {@code meetingUrl} é null quando o evento não tem link de reunião. {@code seriesKey} é o id
     * da série quando a reunião se repete (Google recurringEventId, Outlook seriesMasterId), null quando é avulsa.
     */
    record EventData(String externalId, String title, Instant startsAt, Instant endsAt, String meetingUrl,
                     String organizerEmail, boolean organizerSelf, List<Attendee> attendees, boolean cancelled, String seriesKey) {

        public EventData(String externalId, String title, Instant startsAt, Instant endsAt, String meetingUrl,
                         String organizerEmail, boolean organizerSelf, List<Attendee> attendees, boolean cancelled) {
            this(externalId, title, startsAt, endsAt, meetingUrl, organizerEmail, organizerSelf, attendees, cancelled, null);
        }
    }

    /**
     * Resultado de uma sincronização. {@code fullSync}: a lista é completa (não incremental), então o que não veio
     * e ainda está no futuro foi apagado na agenda. {@code nextSyncToken}: guardar para a próxima rodada.
     */
    record SyncResult(List<EventData> events, String nextSyncToken, boolean fullSync, String accountEmail) {}

    /** Canal (Google) ou assinatura (Microsoft) de notificações em tempo real. */
    record Watch(String id, String resourceId, Instant expiresAt) {}

    /** O usuário revogou o acesso ou o refresh token venceu: precisa conectar de novo. */
    class AccessRevokedException extends RuntimeException {
        public AccessRevokedException(String message) { super(message); }
    }

    CalendarType type();

    /** false quando faltam as variáveis de ambiente do fornecedor. */
    boolean available();

    String authorizationUrl(String state, String callbackUrl);

    Tokens exchange(String code, String callbackUrl);

    Tokens refresh(String refreshToken);

    /**
     * Eventos entre {@code from} e {@code to}. Com {@code syncToken} só o que mudou desde a última vez; se o token
     * venceu (Google 410), o fornecedor refaz tudo sozinho e devolve {@code fullSync = true}.
     */
    SyncResult sync(String accessToken, String syncToken, Instant from, Instant to, String accountEmail);

    /** Pede notificações em {@code notificationUrl}. Vazio quando o fornecedor não suporta; o polling cobre. */
    default Optional<Watch> watch(String accessToken, String notificationUrl, String clientToken) { return Optional.empty(); }

    default Optional<Watch> renewWatch(String accessToken, Watch current, String notificationUrl, String clientToken) {
        return watch(accessToken, notificationUrl, clientToken);
    }

    default void stopWatch(String accessToken, String watchId, String resourceId) {}
}
