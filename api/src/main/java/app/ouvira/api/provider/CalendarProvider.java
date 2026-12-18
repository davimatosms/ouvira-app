package app.ouvira.api.provider;

import app.ouvira.api.model.CalendarType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Fornecedor de agenda (Google Calendar, Outlook). Lê os eventos; a única escrita é pôr ou tirar o robô da lista de
 * convidados de um evento que a própria pessoa organiza, quando ela pede (#472).
 */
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

    /** O organizador não deixa os convidados chamarem outras pessoas: o robô não pode entrar no convite (#466). */
    class GuestInviteNotAllowedException extends RuntimeException {
        public GuestInviteNotAllowedException() { super("O organizador não deixa os convidados chamarem outras pessoas."); }
    }

    CalendarType type();

    /** false quando faltam as variáveis de ambiente do fornecedor. */
    boolean available();

    String authorizationUrl(String state, String callbackUrl);

    /** Com {@code editEvents}, pede também a permissão de mudar os convidados dos eventos da agenda (#472, #466). */
    default String authorizationUrl(String state, String callbackUrl, boolean editEvents) {
        return authorizationUrl(state, callbackUrl);
    }

    /** A permissão de mudar convidados foi dada nesta conexão ({@code scopes} é o que o fornecedor devolveu). */
    default boolean canEditEvents(String scopes) { return false; }

    /**
     * Põe ({@code present}) ou tira {@code email} dos convidados do evento, sem avisar os outros convidados. Num evento em
     * que a pessoa é convidada e o organizador não deixa convidar outras pessoas, lança {@link GuestInviteNotAllowedException}.
     */
    default void setGuest(String accessToken, String externalId, String email, boolean present) {
        throw new UnsupportedOperationException("Esta agenda não muda convidados.");
    }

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
