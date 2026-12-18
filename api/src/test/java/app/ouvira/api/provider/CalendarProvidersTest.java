package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import app.ouvira.api.provider.CalendarProvider.EventData;
import app.ouvira.api.provider.CalendarProvider.SyncResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Agendas com JSON de exemplo (formatos reais do Google Calendar e do Microsoft Graph); nada sai para a internet. */
class CalendarProvidersTest {

    static final ObjectMapper JSON = new ObjectMapper();
    static final Instant FROM = Instant.parse("2026-12-07T00:00:00Z");
    static final Instant TO = Instant.parse("2026-12-21T00:00:00Z");

    static final String GOOGLE_EVENTS = """
            {"summary":"ana@empresa.com","nextSyncToken":"SYNC-2","items":[
              {"id":"e1","status":"confirmed","summary":"Daily","recurringEventId":"daily-serie","start":{"dateTime":"2026-12-08T10:00:00-03:00"},
               "end":{"dateTime":"2026-12-08T10:30:00-03:00"},"hangoutLink":"https://meet.google.com/abc-defg-hij",
               "organizer":{"email":"ana@empresa.com","self":true},
               "attendees":[{"email":"ana@empresa.com","self":true},{"email":"bia@empresa.com","displayName":"Bia"},
                            {"email":"sala-3@resource.calendar.google.com","resource":true},{"email":"carlos@cliente.com.br"}]},
              {"id":"e2","status":"confirmed","summary":"Almoço","start":{"dateTime":"2026-12-08T12:00:00-03:00"},
               "end":{"dateTime":"2026-12-08T13:00:00-03:00"},"location":"Restaurante"},
              {"id":"e3","status":"confirmed","summary":"Com Teams","start":{"dateTime":"2026-12-09T09:00:00-03:00"},
               "end":{"dateTime":"2026-12-09T10:00:00-03:00"},
               "description":"Participe: https://teams.microsoft.com/l/meetup-join/19%3ameeting_x%40thread.v2/0?context=%7b%7d",
               "organizer":{"email":"bia@empresa.com"}},
              {"id":"e4","status":"cancelled"},
              {"id":"e5","status":"confirmed","summary":"Feriado","start":{"date":"2026-12-25"},"end":{"date":"2026-12-26"}},
              {"id":"e6","status":"confirmed","summary":"Conferência","start":{"dateTime":"2026-12-10T09:00:00Z"},
               "end":{"dateTime":"2026-12-10T10:00:00Z"},
               "conferenceData":{"entryPoints":[{"entryPointType":"phone","uri":"tel:+551100000000"},
                                                {"entryPointType":"video","uri":"https://meet.google.com/xyz-wvut-rst"}]}}
            ]}""";

    @Test
    void googleConverteEventosComLinkConvidadosECancelados() throws Exception {
        List<EventData> out = GoogleCalendarProvider.parseEvents(JSON.readTree(GOOGLE_EVENTS));

        assertEquals(5, out.size(), "o evento de dia inteiro é ignorado");
        EventData daily = out.get(0);
        assertEquals("e1", daily.externalId());
        assertEquals("https://meet.google.com/abc-defg-hij", daily.meetingUrl());
        assertEquals(Instant.parse("2026-12-08T13:00:00Z"), daily.startsAt());
        assertTrue(daily.organizerSelf());
        assertEquals(3, daily.attendees().size(), "a sala de reunião (resource) não é convidado");
        assertTrue(daily.attendees().get(0).self());
        assertEquals("daily-serie", daily.seriesKey(), "data de uma reunião que se repete");
        assertNull(out.get(2).seriesKey(), "reunião avulsa");

        assertNull(out.get(1).meetingUrl(), "evento sem link não tem robô");
        assertTrue(out.get(2).meetingUrl().startsWith("https://teams.microsoft.com/l/meetup-join/"), "Teams convidado pelo Google");
        assertTrue(out.get(3).cancelled());
        assertEquals("https://meet.google.com/xyz-wvut-rst", out.get(4).meetingUrl(), "entryPoint de vídeo, não o telefone");
    }

    @Test
    void googleSincronizaComSyncTokenERecomecaQuandoEle410() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        GoogleCalendarProvider google = new GoogleCalendarProvider(b, "cid", "secret", "https://g.test", "https://o.test");

        // 1) incremental com o token guardado: o Google diz que ele venceu
        server.expect(requestTo(org.hamcrest.Matchers.containsString("syncToken=OLD")))
                .andRespond(withStatus(HttpStatus.GONE));
        // 2) recomeça com a janela de datas e devolve o token novo
        server.expect(requestTo(org.hamcrest.Matchers.allOf(org.hamcrest.Matchers.containsString("timeMin="),
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("syncToken")))))
                .andExpect(header("Authorization", "Bearer tok"))
                .andRespond(withSuccess(GOOGLE_EVENTS, MediaType.APPLICATION_JSON));

        SyncResult r = google.sync("tok", "OLD", FROM, TO, null);

        assertTrue(r.fullSync());
        assertEquals("SYNC-2", r.nextSyncToken());
        assertEquals("ana@empresa.com", r.accountEmail());
        assertEquals(5, r.events().size());
        server.verify();
    }

    @Test
    void googleIncrementalUsaSoOSyncToken() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        GoogleCalendarProvider google = new GoogleCalendarProvider(b, "cid", "secret", "https://g.test", "https://o.test");
        server.expect(requestTo(org.hamcrest.Matchers.allOf(org.hamcrest.Matchers.containsString("syncToken=T1"),
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("timeMin")))))
                .andRespond(withSuccess("{\"items\":[{\"id\":\"e4\",\"status\":\"cancelled\"}],\"nextSyncToken\":\"T2\"}", MediaType.APPLICATION_JSON));

        SyncResult r = google.sync("tok", "T1", FROM, TO, null);

        assertFalse(r.fullSync());
        assertEquals("T2", r.nextSyncToken());
        assertTrue(r.events().get(0).cancelled());
    }

    @Test
    void googleCodificaDatasETokensUmaVezSo() {
        // Produção: a query já codificada era codificada de novo (":" virava %253A) e o Google respondia 400.
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        GoogleCalendarProvider google = new GoogleCalendarProvider(b, "cid", "secret", "https://g.test", "https://o.test");
        server.expect(requestTo("https://g.test/calendar/v3/calendars/primary/events?singleEvents=true&showDeleted=true"
                        + "&maxResults=250&timeMin=2026-12-17T02%3A03%3A57.123Z&timeMax=2027-01-17T02%3A03%3A57Z"))
                .andRespond(withSuccess("{\"items\":[],\"nextPageToken\":\"p/1+x=\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.endsWith("&pageToken=p%2F1%2Bx%3D")))
                .andRespond(withSuccess("{\"items\":[],\"nextSyncToken\":\"CPj/a+b==\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.endsWith("&maxResults=250&syncToken=CPj%2Fa%2Bb%3D%3D")))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        SyncResult first = google.sync("tok", null, Instant.parse("2026-12-17T02:03:57.123Z"), Instant.parse("2027-01-17T02:03:57Z"), null);
        google.sync("tok", first.nextSyncToken(), FROM, TO, null);

        assertEquals("CPj/a+b==", first.nextSyncToken());
        server.verify();
    }

    @Test
    void outlookCodificaAsDatasUmaVezSo() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        OutlookCalendarProvider outlook = new OutlookCalendarProvider(b, "cid", "secret", "https://graph.test", "https://login.test");
        server.expect(requestTo("https://graph.test/v1.0/me/calendarView/delta?startDateTime=2026-12-07T00%3A00%3A00Z"
                        + "&endDateTime=2026-12-21T00%3A00%3A00Z"))
                .andRespond(withSuccess("{\"value\":[],\"@odata.deltaLink\":\"https://graph.test/d?$deltatoken=D1\"}", MediaType.APPLICATION_JSON));

        outlook.sync("tok", null, FROM, TO, "ana@empresa.com");

        server.verify();
    }

    @Test
    void googleDisponivelSoComIdESegredoEPedeOEscopoMinimo() {
        GoogleCalendarProvider google = new GoogleCalendarProvider(RestClient.builder(), "cid", "secret");
        assertTrue(google.available());
        assertFalse(new GoogleCalendarProvider(RestClient.builder(), "", "").available());
        String url = google.authorizationUrl("st", "https://api/cb");
        assertTrue(url.contains("calendar.events.readonly"));
        assertTrue(url.contains("access_type=offline"));
        assertFalse(url.contains("calendar.readonly") && !url.contains("events.readonly"));
    }

    @Test
    void googleSoPedeAPermissaoDeEditarQuandoPodePorORoboNoConvite() {
        GoogleCalendarProvider google = new GoogleCalendarProvider(RestClient.builder(), "cid", "secret");
        String full = java.net.URLEncoder.encode(GoogleCalendarProvider.EDIT_SCOPE, java.nio.charset.StandardCharsets.UTF_8) + "&";
        assertEquals("https://www.googleapis.com/auth/calendar.events", GoogleCalendarProvider.EDIT_SCOPE);   // escopo amplo (#466)
        assertFalse(google.authorizationUrl("st", "https://api/cb", false).contains(full));
        String url = google.authorizationUrl("st", "https://api/cb", true);
        assertTrue(url.contains(full) && url.contains("calendar.events.readonly"));
        assertFalse(google.canEditEvents(GoogleCalendarProvider.SCOPE + " https://www.googleapis.com/auth/calendar.events.owned"));
        assertTrue(google.canEditEvents(GoogleCalendarProvider.SCOPE + " " + GoogleCalendarProvider.EDIT_SCOPE));
        assertFalse(google.canEditEvents(GoogleCalendarProvider.SCOPE));
        assertFalse(google.canEditEvents(null));
    }

    @Test
    void googlePoeORoboNoConviteSemAvisarNinguemEMantemQuemJaEstava() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        GoogleCalendarProvider google = new GoogleCalendarProvider(b, "cid", "secret", "https://g.test", "https://o.test");
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://g.test/calendar/v3/calendars/primary/events/ev1?fields=attendees")))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer tok"))
                .andRespond(withSuccess("{\"attendees\":[{\"email\":\"ana@empresa.com\",\"responseStatus\":\"accepted\"}]}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://g.test/calendar/v3/calendars/primary/events/ev1?sendUpdates=none"))
                .andExpect(method(org.springframework.http.HttpMethod.PATCH))
                .andExpect(jsonPath("$.attendees.length()").value(2))
                .andExpect(jsonPath("$.attendees[0].responseStatus").value("accepted"))
                .andExpect(jsonPath("$.attendees[1].email").value("robo@exemplo.com"))
                .andRespond(withSuccess());

        google.setGuest("tok", "ev1", "robo@exemplo.com", true);
        server.verify();
    }

    @Test
    void googleTiraORoboENaoGravaQuandoNadaMuda() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        GoogleCalendarProvider google = new GoogleCalendarProvider(b, "cid", "secret", "https://g.test", "https://o.test");
        server.expect(requestTo(org.hamcrest.Matchers.containsString("fields=attendees")))
                .andRespond(withSuccess("{\"attendees\":[{\"email\":\"ana@empresa.com\"},{\"email\":\"Robo@Exemplo.com\"}]}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("sendUpdates=none")))
                .andExpect(jsonPath("$.attendees.length()").value(1))
                .andExpect(jsonPath("$.attendees[0].email").value("ana@empresa.com"))
                .andRespond(withSuccess());
        google.setGuest("tok", "ev1", "robo@exemplo.com", false);
        server.verify();

        server.reset();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("fields=attendees")))
                .andRespond(withSuccess("{\"attendees\":[{\"email\":\"ana@empresa.com\"}]}", MediaType.APPLICATION_JSON));
        google.setGuest("tok", "ev1", "robo@exemplo.com", false);   // já não estava: só a leitura
        server.verify();
    }

    @Test
    void googleNaoMexeNoConviteDeOutraPessoaQuandoOOrganizadorNaoDeixa() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        GoogleCalendarProvider google = new GoogleCalendarProvider(b, "cid", "secret", "https://g.test", "https://o.test");
        server.expect(requestTo(org.hamcrest.Matchers.containsString("guestsCanInviteOthers")))
                .andRespond(withSuccess("{\"attendees\":[{\"email\":\"ana@empresa.com\"}],"
                        + "\"organizer\":{\"email\":\"bia@outra.com\"},\"guestsCanInviteOthers\":false}", MediaType.APPLICATION_JSON));
        assertThrows(CalendarProvider.GuestInviteNotAllowedException.class,
                () -> google.setGuest("tok", "ev1", "robo@exemplo.com", true));
        server.verify();   // sem PATCH

        server.reset();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("guestsCanInviteOthers")))
                .andRespond(withSuccess("{\"attendees\":[{\"email\":\"ana@empresa.com\"}],"
                        + "\"organizer\":{\"email\":\"bia@outra.com\"}}", MediaType.APPLICATION_JSON));   // omitido = pode
        server.expect(requestTo(org.hamcrest.Matchers.containsString("sendUpdates=none")))
                .andExpect(jsonPath("$.attendees.length()").value(2))
                .andRespond(withSuccess());
        google.setGuest("tok", "ev1", "robo@exemplo.com", true);
        server.verify();
    }

    static final String GRAPH_DELTA = """
            {"@odata.deltaLink":"https://graph.test/v1.0/me/calendarView/delta?$deltatoken=D2","value":[
              {"id":"m1","subject":"Reunião com cliente","isCancelled":false,"isAllDay":false,"seriesMasterId":"serie-m",
               "start":{"dateTime":"2026-12-08T13:00:00.0000000","timeZone":"UTC"},
               "end":{"dateTime":"2026-12-08T14:00:00.0000000","timeZone":"UTC"},
               "onlineMeeting":{"joinUrl":"https://teams.microsoft.com/l/meetup-join/19%3ameeting_z%40thread.v2/0?context=%7b%7d"},
               "organizer":{"emailAddress":{"address":"Ana@Empresa.com","name":"Ana"}},
               "attendees":[{"type":"required","emailAddress":{"address":"ana@empresa.com","name":"Ana"}},
                            {"type":"required","emailAddress":{"address":"carlos@cliente.com.br","name":"Carlos"}},
                            {"type":"resource","emailAddress":{"address":"sala@empresa.com"}}]},
              {"id":"m2","subject":"Almoço","isCancelled":false,
               "start":{"dateTime":"2026-12-08T15:00:00.0000000","timeZone":"UTC"},
               "end":{"dateTime":"2026-12-08T16:00:00.0000000","timeZone":"UTC"},"attendees":[]},
              {"id":"m3","@removed":{"reason":"deleted"}},
              {"id":"m4","subject":"Meet no Outlook","isCancelled":false,
               "start":{"dateTime":"2026-12-09T13:00:00.0000000","timeZone":"UTC"},
               "end":{"dateTime":"2026-12-09T14:00:00.0000000","timeZone":"UTC"},
               "body":{"contentType":"html","content":"<p>Entre: <a href=\\"https://meet.google.com/abc-defg-hij\\">link</a></p>"},"attendees":[]}
            ]}""";

    @Test
    void outlookConverteEventosDoGraphIMarcaQuemSouEu() throws Exception {
        JsonNode body = JSON.readTree(GRAPH_DELTA);
        List<EventData> out = OutlookCalendarProvider.parseEvents(body, "ana@empresa.com");

        assertEquals(4, out.size());
        EventData m1 = out.get(0);
        assertTrue(m1.meetingUrl().startsWith("https://teams.microsoft.com/l/meetup-join/"));
        assertEquals(Instant.parse("2026-12-08T13:00:00Z"), m1.startsAt());
        assertTrue(m1.organizerSelf(), "e-mail comparado sem diferenciar maiúsculas");
        assertEquals(2, m1.attendees().size(), "a sala (resource) não conta");
        assertTrue(m1.attendees().get(0).self());
        assertEquals("serie-m", m1.seriesKey());
        assertNull(out.get(3).seriesKey());
        assertNull(out.get(1).meetingUrl());
        assertTrue(out.get(2).cancelled(), "@removed do delta vira cancelado");
        assertEquals("https://meet.google.com/abc-defg-hij", out.get(3).meetingUrl(), "link do Meet no corpo do convite");
    }

    @Test
    void outlookSegueNextLinkEGuardaODeltaLink() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        OutlookCalendarProvider outlook = new OutlookCalendarProvider(b, "cid", "secret", "https://graph.test", "https://login.test");

        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1.0/me/calendarView/delta?startDateTime=")))
                .andExpect(header("Prefer", org.hamcrest.Matchers.containsString("outlook.timezone=\"UTC\"")))
                .andRespond(withSuccess("{\"@odata.nextLink\":\"https://graph.test/v1.0/me/calendarView/delta?$skiptoken=P2\",\"value\":[]}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://graph.test/v1.0/me/calendarView/delta?$skiptoken=P2"))
                .andRespond(withSuccess(GRAPH_DELTA, MediaType.APPLICATION_JSON));

        SyncResult r = outlook.sync("tok", null, FROM, TO, "ana@empresa.com");

        assertTrue(r.fullSync());
        assertEquals("https://graph.test/v1.0/me/calendarView/delta?$deltatoken=D2", r.nextSyncToken());
        assertEquals(4, r.events().size());
        server.verify();
    }

    @Test
    void outlookRecomecaQuandoODeltaLinkVence() {
        RestClient.Builder b = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(b).build();
        OutlookCalendarProvider outlook = new OutlookCalendarProvider(b, "cid", "secret", "https://graph.test", "https://login.test");
        server.expect(requestTo("https://graph.test/v1.0/me/calendarView/delta?$deltatoken=OLD")).andRespond(withStatus(HttpStatus.GONE));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("startDateTime=")))
                .andRespond(withSuccess(GRAPH_DELTA, MediaType.APPLICATION_JSON));

        SyncResult r = outlook.sync("tok", "https://graph.test/v1.0/me/calendarView/delta?$deltatoken=OLD", FROM, TO, null);
        assertTrue(r.fullSync());
        server.verify();
    }

    @Test
    void outlookPedeSoLeituraDaAgenda() {
        OutlookCalendarProvider outlook = new OutlookCalendarProvider(RestClient.builder(), "cid", "secret");
        String url = outlook.authorizationUrl("st", "https://api/cb");
        assertTrue(url.contains("Calendars.Read"));
        assertFalse(url.contains("ReadWrite"));
        assertTrue(url.contains("offline_access"));
    }

    @Test
    void assinaturaSoComHttps() {
        OutlookCalendarProvider outlook = new OutlookCalendarProvider(RestClient.builder(), "cid", "secret");
        assertTrue(outlook.watch("tok", "http://localhost:8080/push", "st").isEmpty(), "sem HTTPS o polling cobre");
        GoogleCalendarProvider google = new GoogleCalendarProvider(RestClient.builder(), "cid", "secret");
        assertTrue(google.watch("tok", "http://localhost:8080/push", "st").isEmpty());
    }
}
