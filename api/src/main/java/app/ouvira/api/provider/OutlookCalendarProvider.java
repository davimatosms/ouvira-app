package app.ouvira.api.provider;

import static app.ouvira.api.provider.ProviderCalls.enc;

import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import app.ouvira.api.model.CalendarType;
import app.ouvira.api.service.MeetingLinks;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Outlook / Microsoft 365 pelo Microsoft Graph. Escopos: {@code Calendars.Read} (só leitura dos eventos),
 * {@code User.Read} (e-mail da conta) e {@code offline_access} (refresh token). Sincronização incremental com
 * {@code calendarView/delta} (o deltaLink fica em {@code sync_token}); avisos com assinaturas de {@code me/events}.
 */
@Component
public class OutlookCalendarProvider implements CalendarProvider {

    static final String SCOPE = "offline_access Calendars.Read User.Read";
    private static final String SERVICE = "Outlook";
    private static final String GRAPH = "https://graph.microsoft.com";
    private static final String LOGIN = "https://login.microsoftonline.com";
    /** Máximo que o Graph aceita para assinaturas de eventos é de cerca de 3 dias. */
    private static final long SUBSCRIPTION_MINUTES = 4200;

    private static final class GoneException extends RuntimeException {}

    private final RestClient http;
    private final RestClient oauth;
    private final String clientId;
    private final String clientSecret;

    @Autowired
    public OutlookCalendarProvider(RestClient.Builder builder,
                                   @Value("${ouvira.calendar.microsoft.client-id:}") String clientId,
                                   @Value("${ouvira.calendar.microsoft.client-secret:}") String clientSecret) {
        this(ProviderCalls.withTimeout(builder.clone()), clientId, clientSecret, GRAPH, LOGIN);
    }

    OutlookCalendarProvider(RestClient.Builder builder, String clientId, String clientSecret, String graphUrl, String loginUrl) {
        this.http = builder.clone().baseUrl(graphUrl).build();
        this.oauth = builder.clone().baseUrl(loginUrl).build();
        this.clientId = clientId == null ? "" : clientId;
        this.clientSecret = clientSecret == null ? "" : clientSecret;
    }

    @Override
    public CalendarType type() { return CalendarType.OUTLOOK; }

    @Override
    public boolean available() { return !clientId.isBlank() && !clientSecret.isBlank(); }

    @Override
    public String authorizationUrl(String state, String callbackUrl) {
        return LOGIN + "/common/oauth2/v2.0/authorize?client_id=" + enc(clientId) + "&response_type=code&response_mode=query"
                + "&redirect_uri=" + enc(callbackUrl) + "&scope=" + enc(SCOPE) + "&state=" + enc(state);
    }

    @Override
    public Tokens exchange(String code, String callbackUrl) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("code", code);
        form.add("redirect_uri", callbackUrl);
        form.add("grant_type", "authorization_code");
        form.add("scope", SCOPE);
        Tokens t = token(form, null);
        JsonNode me = ProviderCalls.run(SERVICE, () -> http.get().uri("/v1.0/me")
                .header("Authorization", "Bearer " + t.accessToken()).retrieve().body(JsonNode.class));
        String email = me.path("mail").asText(me.path("userPrincipalName").asText(null));
        return new Tokens(t.accessToken(), t.refreshToken(), t.expiresAt(), t.scopes(), email);
    }

    @Override
    public Tokens refresh(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("refresh_token", refreshToken);
        form.add("grant_type", "refresh_token");
        form.add("scope", SCOPE);
        return token(form, refreshToken);
    }

    private Tokens token(MultiValueMap<String, String> form, String keepRefresh) {
        JsonNode body = ProviderCalls.run(SERVICE, () -> {
            try {
                return oauth.post().uri("/common/oauth2/v2.0/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form).retrieve().body(JsonNode.class);
            } catch (HttpClientErrorException e) {
                if (e.getResponseBodyAsString().contains("invalid_grant")) {
                    throw new AccessRevokedException("O Outlook foi desconectado. Conecte de novo.");
                }
                throw e;
            }
        });
        String access = body.path("access_token").asText("");
        if (access.isBlank()) throw new IntegrationProviderException(Kind.FAILED, "A Microsoft não devolveu o acesso. Tente conectar de novo.");
        return new Tokens(access, body.path("refresh_token").asText(keepRefresh),
                Instant.now().plusSeconds(body.path("expires_in").asLong(3600)), body.path("scope").asText(SCOPE), null);
    }

    @Override
    public SyncResult sync(String accessToken, String deltaLink, Instant from, Instant to, String accountEmail) {
        try {
            return delta(accessToken, deltaLink, from, to, accountEmail);
        } catch (GoneException e) {
            return delta(accessToken, null, from, to, accountEmail);   // deltaLink venceu: recomeça do zero
        }
    }

    private SyncResult delta(String token, String deltaLink, Instant from, Instant to, String account) {
        List<EventData> events = new ArrayList<>();
        // a primeira chamada é relativa; as seguintes (nextLink) vêm absolutas do Graph
        // datas como variáveis do template, codificadas uma vez só pelo RestClient (ver GoogleCalendarProvider)
        String first = deltaLink == null ? "/v1.0/me/calendarView/delta?startDateTime={start}&endDateTime={end}" : null;
        Map<String, String> firstVars = deltaLink == null ? Map.of("start", from.toString(), "end", to.toString()) : Map.of();
        String nextDelta = null;
        URI absolute = deltaLink != null ? URI.create(deltaLink) : null;
        for (int page = 0; page < 30; page++) {
            URI target = absolute;
            String relative = page == 0 ? first : null;
            JsonNode body = ProviderCalls.run(SERVICE, () -> {
                try {
                    RestClient.RequestHeadersSpec<?> req = target != null ? http.get().uri(target) : http.get().uri(relative, firstVars);
                    return req.header("Authorization", "Bearer " + token)
                            .header("Prefer", "outlook.timezone=\"UTC\", odata.maxpagesize=100")
                            .retrieve().body(JsonNode.class);
                } catch (HttpClientErrorException.Gone e) {
                    throw new GoneException();
                }
            });
            events.addAll(parseEvents(body, account));
            String nextLink = body.path("@odata.nextLink").asText(null);
            if (nextLink == null) {
                nextDelta = body.path("@odata.deltaLink").asText(null);
                break;
            }
            absolute = URI.create(nextLink);
        }
        return new SyncResult(events, nextDelta, deltaLink == null, null);
    }

    /** Converte a resposta de {@code calendarView/delta} (testável com JSON de exemplo). {@code accountEmail} marca quem é "eu". */
    public static List<EventData> parseEvents(JsonNode body, String accountEmail) {
        List<EventData> out = new ArrayList<>();
        for (JsonNode e : body.path("value")) {
            String id = e.path("id").asText("");
            if (id.isBlank()) continue;
            if (e.has("@removed") || e.path("isCancelled").asBoolean(false)) {
                out.add(new EventData(id, null, null, null, null, null, false, List.of(), true));
                continue;
            }
            Instant start = time(e.path("start"));
            Instant end = time(e.path("end"));
            if (start == null || end == null || e.path("isAllDay").asBoolean(false)) continue;
            String url = MeetingLinks.find(e.path("onlineMeeting").path("joinUrl").asText(null),
                    e.path("onlineMeetingUrl").asText(null), e.path("location").path("displayName").asText(null),
                    e.path("body").path("content").asText(null), e.path("bodyPreview").asText(null))
                    .map(MeetingLinks.Link::url).orElse(null);
            String organizer = e.path("organizer").path("emailAddress").path("address").asText(null);
            List<Attendee> attendees = new ArrayList<>();
            for (JsonNode a : e.path("attendees")) {
                if ("resource".equals(a.path("type").asText())) continue;
                String email = a.path("emailAddress").path("address").asText("");
                if (!email.isBlank()) attendees.add(new Attendee(email, a.path("emailAddress").path("name").asText(null), same(email, accountEmail)));
            }
            String series = e.path("seriesMasterId").asText(null);
            out.add(new EventData(id, e.path("subject").asText(null), start, end, url, organizer, same(organizer, accountEmail), attendees, false,
                    series == null || series.isBlank() ? null : series));
        }
        return out;
    }

    private static boolean same(String a, String b) {
        return a != null && b != null && a.toLowerCase(Locale.ROOT).equals(b.toLowerCase(Locale.ROOT));
    }

    private static Instant time(JsonNode node) {
        String dt = node.path("dateTime").asText(null);
        if (dt == null) return null;
        return LocalDateTime.parse(dt).toInstant(ZoneOffset.UTC);   // pedimos o fuso UTC no header Prefer
    }

    @Override
    public Optional<Watch> watch(String accessToken, String notificationUrl, String clientState) {
        if (!notificationUrl.startsWith("https://")) return Optional.empty();   // o Graph só avisa em HTTPS
        Instant expires = Instant.now().plusSeconds(SUBSCRIPTION_MINUTES * 60);
        Map<String, Object> req = Map.of("changeType", "created,updated,deleted", "notificationUrl", notificationUrl,
                "resource", "me/events", "expirationDateTime", expires.toString(), "clientState", clientState);
        JsonNode body = ProviderCalls.run(SERVICE, () -> http.post().uri("/v1.0/subscriptions")
                .header("Authorization", "Bearer " + accessToken).contentType(MediaType.APPLICATION_JSON)
                .body(req).retrieve().body(JsonNode.class));
        return Optional.of(new Watch(body.path("id").asText(), null, expires));
    }

    @Override
    public Optional<Watch> renewWatch(String accessToken, Watch current, String notificationUrl, String clientState) {
        Instant expires = Instant.now().plusSeconds(SUBSCRIPTION_MINUTES * 60);
        try {
            ProviderCalls.run(SERVICE, () -> http.patch().uri("/v1.0/subscriptions/{id}", current.id())
                    .header("Authorization", "Bearer " + accessToken).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("expirationDateTime", expires.toString())).retrieve().toBodilessEntity());
            return Optional.of(new Watch(current.id(), null, expires));
        } catch (IntegrationProviderException e) {
            return watch(accessToken, notificationUrl, clientState);   // assinatura sumiu: cria outra
        }
    }

    @Override
    public void stopWatch(String accessToken, String watchId, String resourceId) {
        ProviderCalls.run(SERVICE, () -> http.delete().uri("/v1.0/subscriptions/{id}", watchId)
                .header("Authorization", "Bearer " + accessToken).retrieve().toBodilessEntity());
    }
}
