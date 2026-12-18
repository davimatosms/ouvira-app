package app.ouvira.api.provider;

import static app.ouvira.api.provider.ProviderCalls.enc;

import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import app.ouvira.api.model.CalendarType;
import app.ouvira.api.service.MeetingLinks;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Google Calendar (OAuth 2.0 web). Escopo único: {@code calendar.events.readonly}, o mais estreito que ainda traz
 * os eventos em que a pessoa foi convidada, com o link do Meet ({@code hangoutLink}/{@code conferenceData}) e os
 * convidados. Sincronização incremental com {@code syncToken}; avisos em tempo real com {@code events.watch}.
 * É um escopo sensível: o app precisa passar pela verificação do Google (ver api/README.md).
 */
@Component
public class GoogleCalendarProvider implements CalendarProvider {

    static final String SCOPE = "https://www.googleapis.com/auth/calendar.events.readonly";
    /** Só agendas da própria pessoa: ver, criar, mudar e apagar eventos. Usado só para pôr o robô no convite (#472). */
    /** Escopo amplo (#466): deixa pôr o robô também nas reuniões em que a pessoa é convidada, não só nas que organiza. */
    static final String EDIT_SCOPE = "https://www.googleapis.com/auth/calendar.events";
    private static final String SERVICE = "Google Calendar";
    private static final String API = "https://www.googleapis.com";

    private static final class GoneException extends RuntimeException {}

    private final RestClient http;
    private final RestClient oauth;
    private final String clientId;
    private final String clientSecret;

    @Autowired
    public GoogleCalendarProvider(RestClient.Builder builder,
                                  @Value("${ouvira.calendar.google.client-id:}") String clientId,
                                  @Value("${ouvira.calendar.google.client-secret:}") String clientSecret) {
        this(ProviderCalls.withTimeout(builder.clone()), clientId, clientSecret, API, "https://oauth2.googleapis.com");
    }

    GoogleCalendarProvider(RestClient.Builder builder, String clientId, String clientSecret, String apiUrl, String oauthUrl) {
        this.http = builder.clone().baseUrl(apiUrl).build();
        this.oauth = builder.clone().baseUrl(oauthUrl).build();
        this.clientId = clientId == null ? "" : clientId;
        this.clientSecret = clientSecret == null ? "" : clientSecret;
    }

    @Override
    public CalendarType type() { return CalendarType.GOOGLE; }

    @Override
    public boolean available() { return !clientId.isBlank() && !clientSecret.isBlank(); }

    @Override
    public String authorizationUrl(String state, String callbackUrl) {
        return authorizationUrl(state, callbackUrl, false);
    }

    @Override
    public String authorizationUrl(String state, String callbackUrl, boolean editEvents) {
        String scope = editEvents ? SCOPE + " " + EDIT_SCOPE : SCOPE;
        return "https://accounts.google.com/o/oauth2/v2/auth?client_id=" + enc(clientId)
                + "&redirect_uri=" + enc(callbackUrl) + "&response_type=code&scope=" + enc(scope)
                + "&access_type=offline&prompt=consent&state=" + enc(state);
    }

    @Override
    public boolean canEditEvents(String scopes) {
        return scopes != null && List.of(scopes.split(" ")).contains(EDIT_SCOPE);
    }

    /**
     * Lê os convidados atuais e grava a lista com o e-mail a mais (ou a menos). {@code sendUpdates=none}: ninguém recebe
     * e-mail do Google por causa disso. Quem já está na lista fica como está (resposta, nome, opcional). Em reunião de
     * outra pessoa, só muda se o organizador deixou os convidados chamarem outras pessoas ({@code guestsCanInviteOthers},
     * que o Google omite quando é {@code true}).
     */
    @Override
    public void setGuest(String accessToken, String externalId, String email, boolean present) {
        JsonNode event = ProviderCalls.run(SERVICE, () -> http.get()
                .uri(b -> b.path("/calendar/v3/calendars/primary/events/{id}").queryParam("fields", "attendees,organizer,guestsCanInviteOthers").build(externalId))
                .header("Authorization", "Bearer " + accessToken).retrieve().body(JsonNode.class));
        List<Object> attendees = new ArrayList<>();
        boolean already = false;
        for (JsonNode a : event.path("attendees")) {
            boolean same = email.equalsIgnoreCase(a.path("email").asText(""));
            already |= same;
            if (!same || present) attendees.add(a);
        }
        if (already == present) return;   // nada a mudar
        if (!event.path("organizer").path("self").asBoolean(false) && !event.path("guestsCanInviteOthers").asBoolean(true)) {
            throw new GuestInviteNotAllowedException();
        }
        if (present) attendees.add(Map.of("email", email));
        Map<String, Object> patch = Map.of("attendees", attendees);
        ProviderCalls.run(SERVICE, () -> http.patch()
                .uri(b -> b.path("/calendar/v3/calendars/primary/events/{id}").queryParam("sendUpdates", "none").build(externalId))
                .header("Authorization", "Bearer " + accessToken).contentType(MediaType.APPLICATION_JSON)
                .body(patch).retrieve().toBodilessEntity());
    }

    @Override
    public Tokens exchange(String code, String callbackUrl) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("redirect_uri", callbackUrl);
        form.add("grant_type", "authorization_code");
        return token(form, null);
    }

    @Override
    public Tokens refresh(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("refresh_token", refreshToken);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("grant_type", "refresh_token");
        return token(form, refreshToken);
    }

    private Tokens token(MultiValueMap<String, String> form, String keepRefresh) {
        JsonNode body = ProviderCalls.run(SERVICE, () -> {
            try {
                return oauth.post().uri("/token").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                        .retrieve().body(JsonNode.class);
            } catch (HttpClientErrorException e) {
                if (e.getResponseBodyAsString().contains("invalid_grant")) {
                    throw new AccessRevokedException("O Google Calendar foi desconectado. Conecte de novo.");
                }
                throw e;
            }
        });
        String access = body.path("access_token").asText("");
        if (access.isBlank()) throw new IntegrationProviderException(Kind.FAILED, "O Google não devolveu o acesso. Tente conectar de novo.");
        String refresh = body.path("refresh_token").asText(keepRefresh);
        Instant expires = Instant.now().plusSeconds(body.path("expires_in").asLong(3600));
        return new Tokens(access, refresh, expires, body.path("scope").asText(SCOPE), null);
    }

    @Override
    public SyncResult sync(String accessToken, String syncToken, Instant from, Instant to, String accountEmail) {
        try {
            return list(accessToken, syncToken, from, to);
        } catch (GoneException e) {
            return list(accessToken, null, from, to);   // syncToken venceu: recomeça do zero
        }
    }

    private SyncResult list(String token, String syncToken, Instant from, Instant to) {
        List<EventData> events = new ArrayList<>();
        String pageToken = null;
        String nextSync = null;
        String account = null;
        for (int page = 0; page < 20; page++) {
            // Os valores vão como variáveis do template: o RestClient codifica cada um uma vez só. Montar a query já
            // codificada fazia o ":" das datas virar %253A, e o Google respondia 400.
            StringBuilder uri = new StringBuilder("/calendar/v3/calendars/primary/events?singleEvents=true&showDeleted=true&maxResults=250");
            Map<String, String> vars = new HashMap<>();
            if (syncToken != null) {
                uri.append("&syncToken={syncToken}");
                vars.put("syncToken", syncToken);
            } else {
                uri.append("&timeMin={timeMin}&timeMax={timeMax}");
                vars.put("timeMin", from.toString());
                vars.put("timeMax", to.toString());
            }
            if (pageToken != null) {
                uri.append("&pageToken={pageToken}");
                vars.put("pageToken", pageToken);
            }
            String template = uri.toString();
            JsonNode body = ProviderCalls.run(SERVICE, () -> {
                try {
                    return http.get().uri(template, vars).header("Authorization", "Bearer " + token).retrieve().body(JsonNode.class);
                } catch (HttpClientErrorException.Gone e) {
                    throw new GoneException();
                }
            });
            events.addAll(parseEvents(body));
            String summary = body.path("summary").asText("");
            if (summary.contains("@")) account = summary;
            pageToken = body.path("nextPageToken").asText(null);
            if (pageToken == null) {
                nextSync = body.path("nextSyncToken").asText(null);
                break;
            }
        }
        return new SyncResult(events, nextSync, syncToken == null, account);
    }

    /** Converte a resposta de {@code events.list} (testável com JSON de exemplo). */
    public static List<EventData> parseEvents(JsonNode body) {
        List<EventData> out = new ArrayList<>();
        for (JsonNode e : body.path("items")) {
            String id = e.path("id").asText("");
            if (id.isBlank()) continue;
            boolean cancelled = "cancelled".equals(e.path("status").asText());
            Instant start = time(e.path("start"));
            Instant end = time(e.path("end"));
            if (cancelled) {
                out.add(new EventData(id, null, start, end, null, null, false, List.of(), true));
                continue;
            }
            if (!e.path("start").has("dateTime") || start == null || end == null) continue;   // evento de dia inteiro: não tem reunião
            List<String> candidates = new ArrayList<>();
            candidates.add(e.path("hangoutLink").asText(null));
            for (JsonNode ep : e.path("conferenceData").path("entryPoints")) {
                if ("video".equals(ep.path("entryPointType").asText())) candidates.add(ep.path("uri").asText(null));
            }
            candidates.add(e.path("location").asText(null));
            candidates.add(e.path("description").asText(null));
            String url = MeetingLinks.find(candidates.toArray(String[]::new)).map(MeetingLinks.Link::url).orElse(null);

            List<Attendee> attendees = new ArrayList<>();
            for (JsonNode a : e.path("attendees")) {
                if (a.path("resource").asBoolean(false)) continue;   // sala de reunião
                String email = a.path("email").asText("");
                if (!email.isBlank()) attendees.add(new Attendee(email, a.path("displayName").asText(null), a.path("self").asBoolean(false)));
            }
            JsonNode org = e.path("organizer");
            out.add(new EventData(id, e.path("summary").asText(null), start, end, url,
                    org.path("email").asText(null), org.path("self").asBoolean(false), attendees, false,
                    blankToNull(e.path("recurringEventId").asText(null))));
        }
        return out;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static Instant time(JsonNode node) {
        String dt = node.path("dateTime").asText(null);
        if (dt != null) return OffsetDateTime.parse(dt).toInstant();
        String date = node.path("date").asText(null);
        return date == null ? null : LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    @Override
    public Optional<Watch> watch(String accessToken, String notificationUrl, String clientToken) {
        if (!notificationUrl.startsWith("https://")) return Optional.empty();   // o Google só avisa em HTTPS
        Map<String, Object> req = Map.of("id", UUID.randomUUID().toString(), "type", "web_hook",
                "address", notificationUrl, "token", clientToken, "params", Map.of("ttl", "604800"));
        JsonNode body = ProviderCalls.run(SERVICE, () -> http.post().uri("/calendar/v3/calendars/primary/events/watch")
                .header("Authorization", "Bearer " + accessToken).contentType(MediaType.APPLICATION_JSON)
                .body(req).retrieve().body(JsonNode.class));
        long expiration = body.path("expiration").asLong(0);
        return Optional.of(new Watch(body.path("id").asText(), body.path("resourceId").asText(null),
                expiration > 0 ? Instant.ofEpochMilli(expiration) : Instant.now().plusSeconds(604800)));
    }

    @Override
    public void stopWatch(String accessToken, String watchId, String resourceId) {
        ProviderCalls.run(SERVICE, () -> http.post().uri("/calendar/v3/channels/stop")
                .header("Authorization", "Bearer " + accessToken).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("id", watchId, "resourceId", resourceId == null ? "" : resourceId)).retrieve().toBodilessEntity());
    }
}
