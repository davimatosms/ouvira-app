package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.AutoJoinRule;
import app.ouvira.api.model.CalendarConnection;
import app.ouvira.api.model.CalendarEvent;
import app.ouvira.api.model.CalendarType;
import app.ouvira.api.model.MeetingPlatform;
import app.ouvira.api.provider.CalendarProvider;
import app.ouvira.api.provider.CalendarProvider.Attendee;
import app.ouvira.api.provider.CalendarProvider.EventData;
import app.ouvira.api.provider.CalendarProvider.SyncResult;
import app.ouvira.api.provider.CalendarProvider.Tokens;
import app.ouvira.api.repository.CalendarConnectionRepository;
import app.ouvira.api.repository.CalendarEventRepository;
import app.ouvira.api.repository.CalendarSeriesChoiceRepository;
import app.ouvira.api.model.CalendarSeriesChoice;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

class CalendarServiceTest {

    static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
    static final String MEET = "https://meet.google.com/abc-defg-hij";

    CalendarProvider provider = mock(CalendarProvider.class);
    CalendarConnectionRepository connections = mock(CalendarConnectionRepository.class);
    CalendarEventRepository events = mock(CalendarEventRepository.class);
    CalendarSeriesChoiceRepository seriesChoices = mock(CalendarSeriesChoiceRepository.class);
    BotService bots = mock(BotService.class);
    BotInvitePolicy invites = mock(BotInvitePolicy.class);
    TokenCipher cipher = new TokenCipher(Base64.getEncoder().encodeToString(new byte[32]));
    OAuthStateService states = new OAuthStateService("segredo-de-teste-com-mais-de-32-caracteres", Clock.fixed(NOW, ZoneOffset.UTC));
    CalendarService service;
    CalendarConnection conn;

    @BeforeEach
    void setUp() {
        when(provider.type()).thenReturn(CalendarType.GOOGLE);
        when(provider.available()).thenReturn(true);
        service = new CalendarService(List.of(provider), connections, events, seriesChoices, bots, invites, cipher, states, new ObjectMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC), mock(PlatformTransactionManager.class),
                "segredo-de-teste-com-mais-de-32-caracteres", "https://app.test", "https://api.test", 5);
        conn = new CalendarConnection(7L, CalendarType.GOOGLE);
        ReflectionTestUtils.setField(conn, "id", 3L);
        conn.setTokens(cipher.encrypt("access", "7:CAL:GOOGLE"), cipher.encrypt("refresh", "7:CAL:GOOGLE"),
                OffsetDateTime.ofInstant(NOW.plusSeconds(3600), ZoneOffset.UTC), "scope", "ana@empresa.com");
        when(bots.ruleOf(7L)).thenReturn(AutoJoinRule.TODAS);
        when(events.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(events.findByConnectionIdAndExternalId(anyLong(), any())).thenReturn(Optional.empty());
        when(events.findByConnectionId(3L)).thenReturn(List.of());
    }

    static EventData data(String id, String url, boolean cancelled, Attendee... attendees) {
        return new EventData(id, "Reunião " + id, NOW.plusSeconds(600), NOW.plusSeconds(2400), url, "ana@empresa.com", true,
                List.of(attendees), cancelled);
    }

    void providerReturns(boolean full, EventData... data) {
        when(provider.sync(any(), any(), any(), any(), any())).thenReturn(new SyncResult(List.of(data), "NEXT", full, null));
    }

    @Test
    void sincronizaGuardaEventosComLinkEReavaliaORobo() {
        providerReturns(true, data("e1", MEET, false, new Attendee("ana@empresa.com", "Ana", true), new Attendee("bia@empresa.com", "Bia", false)),
                data("e2", null, false));

        assertEquals(1, service.sync(conn));

        ArgumentCaptor<CalendarEvent> c = ArgumentCaptor.forClass(CalendarEvent.class);
        verify(events).save(c.capture());
        CalendarEvent ev = c.getValue();
        assertEquals("e1", ev.getExternalId());
        assertEquals(MeetingPlatform.MEET, ev.getPlatform());
        assertEquals(MEET, ev.getMeetingUrl());
        assertTrue(ev.isOrganizerSelf());
        assertFalse(ev.isExternalGuests(), "bia é da mesma empresa");
        verify(bots).reconcile(eq(ev), eq(AutoJoinRule.TODAS), any());
        assertEquals("NEXT", conn.getSyncToken());
        assertNotNull(conn.getLastSyncedAt());
        assertEquals(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC).plusDays(45), conn.getSyncedUntil());
    }

    @Test
    void convidadoDeOutroDominioMarcaExterno() {
        providerReturns(false, data("e1", MEET, false, new Attendee("ana@empresa.com", null, true), new Attendee("carlos@cliente.com.br", null, false)));
        service.sync(conn);
        ArgumentCaptor<CalendarEvent> c = ArgumentCaptor.forClass(CalendarEvent.class);
        verify(events).save(c.capture());
        assertTrue(c.getValue().isExternalGuests());
    }

    @Test
    void emEmailAbertoQualquerOutroConvidadoContaComoExterno() {
        EventData d = data("e1", MEET, false, new Attendee("ana@gmail.com", null, true), new Attendee("bia@gmail.com", null, false));
        assertTrue(CalendarService.hasExternalGuests("ana@gmail.com", d));
        assertFalse(CalendarService.hasExternalGuests("ana@gmail.com", data("e2", MEET, false, new Attendee("ana@gmail.com", null, true))));
    }

    @Test
    void eventoCanceladoNaAgendaSomeEORoboNaoEntra() {
        CalendarEvent existing = new CalendarEvent(7L, 3L, "e1");
        ReflectionTestUtils.setField(existing, "id", 50L);
        when(events.findByConnectionIdAndExternalId(3L, "e1")).thenReturn(Optional.of(existing));
        providerReturns(false, data("e1", null, true));

        service.sync(conn);

        verify(bots).cancelForEvent(eq(50L), any());
        verify(events).delete(existing);
        verify(events, never()).save(any());
    }

    @Test
    void sincronizacaoCompletaApagaOQueSumiuDaAgendaNoFuturo() {
        CalendarEvent sumiu = new CalendarEvent(7L, 3L, "velho");
        sumiu.update("x", OffsetDateTime.ofInstant(NOW.plusSeconds(3600), ZoneOffset.UTC), OffsetDateTime.ofInstant(NOW.plusSeconds(7200), ZoneOffset.UTC),
                MEET, MeetingPlatform.MEET, null, false, false, "[]");
        ReflectionTestUtils.setField(sumiu, "id", 60L);
        CalendarEvent passado = new CalendarEvent(7L, 3L, "passado");
        passado.update("y", OffsetDateTime.ofInstant(NOW.minusSeconds(7200), ZoneOffset.UTC), OffsetDateTime.ofInstant(NOW.minusSeconds(3600), ZoneOffset.UTC),
                MEET, MeetingPlatform.MEET, null, false, false, "[]");
        when(events.findByConnectionId(3L)).thenReturn(List.of(sumiu, passado));
        providerReturns(true, data("e1", MEET, false));

        service.sync(conn);

        verify(events).delete(sumiu);
        verify(events, never()).delete(passado);
    }

    @Test
    void acessoRevogadoMarcaReconexaoSemDerrubar() {
        when(provider.sync(any(), any(), any(), any(), any())).thenThrow(new CalendarProvider.AccessRevokedException("revogado"));
        assertEquals(0, service.sync(conn));
        assertEquals("RECONNECT", conn.getLastError());
    }

    @Test
    void tokenVencidoERenovadoComORefreshToken() {
        conn.setTokens(conn.getAccessTokenEnc(), null, OffsetDateTime.ofInstant(NOW.minusSeconds(10), ZoneOffset.UTC), null, null);
        when(provider.refresh("refresh")).thenReturn(new Tokens("novo", null, NOW.plusSeconds(3600), "scope", null));
        providerReturns(false);

        service.sync(conn);

        verify(provider).sync(eq("novo"), any(), any(), any(), any());
        assertEquals(OffsetDateTime.ofInstant(NOW.plusSeconds(3600), ZoneOffset.UTC), conn.getTokenExpiresAt());
    }

    @Test
    void tokensFicamCifradosNoBanco() {
        assertFalse(conn.getAccessTokenEnc().contains("access"));
        assertFalse(conn.getRefreshTokenEnc().contains("refresh"));
    }

    @Test
    void alternarOEventoReavaliaORoboComAEscolhaDaPessoa() {
        CalendarEvent ev = new CalendarEvent(7L, 3L, "e1");
        ev.update("Daily", OffsetDateTime.ofInstant(NOW.plusSeconds(600), ZoneOffset.UTC), OffsetDateTime.ofInstant(NOW.plusSeconds(2400), ZoneOffset.UTC),
                MEET, MeetingPlatform.MEET, "x@y.com", false, false, "[]");
        ReflectionTestUtils.setField(ev, "id", 9L);
        when(events.findByIdAndOwnerId(9L, 7L)).thenReturn(Optional.of(ev));
        when(bots.forEvent(9L)).thenReturn(Optional.empty());
        when(connections.findById(3L)).thenReturn(Optional.of(conn));

        var response = service.toggle(7L, 9L, false);

        assertEquals(Boolean.FALSE, ev.getAutoJoin());
        assertFalse(response.willJoin());
        verify(bots).reconcile(eq(ev), eq(AutoJoinRule.TODAS), any());
    }

    CalendarEvent eventoDaAna(boolean organizerSelf) {
        CalendarEvent ev = new CalendarEvent(7L, 3L, "e1");
        ev.update("Daily", OffsetDateTime.ofInstant(NOW.plusSeconds(600), ZoneOffset.UTC), OffsetDateTime.ofInstant(NOW.plusSeconds(2400), ZoneOffset.UTC),
                MEET, MeetingPlatform.MEET, "ana@empresa.com", organizerSelf, false, "[]");
        ReflectionTestUtils.setField(ev, "id", 9L);
        when(events.findByIdAndOwnerId(9L, 7L)).thenReturn(Optional.of(ev));
        when(bots.forEvent(9L)).thenReturn(Optional.empty());
        when(connections.findById(3L)).thenReturn(Optional.of(conn));
        return ev;
    }

    void roboNoConviteLigado(boolean permissao) {
        when(invites.availableFor(7L)).thenReturn(true);
        when(invites.email()).thenReturn("robo@exemplo.com");
        when(invites.isBot(any())).thenAnswer(inv -> "robo@exemplo.com".equalsIgnoreCase(inv.getArgument(0)));
        when(provider.canEditEvents(any())).thenReturn(permissao);
    }

    @Test
    void porORoboNoConviteMudaAAgendaELigaORoboNoEvento() {
        roboNoConviteLigado(true);
        CalendarEvent ev = eventoDaAna(true);

        var response = service.inviteBot(7L, 9L, true);

        verify(provider).setGuest("access", "e1", "robo@exemplo.com", true);
        assertTrue(ev.isBotInvited());
        assertEquals(Boolean.TRUE, ev.getAutoJoin());
        assertEquals(Boolean.TRUE, response.botInvited());
        verify(bots).reconcile(eq(ev), eq(AutoJoinRule.TODAS), any());

        service.inviteBot(7L, 9L, false);
        verify(provider).setGuest("access", "e1", "robo@exemplo.com", false);
        assertFalse(ev.isBotInvited());
        assertEquals(Boolean.TRUE, ev.getAutoJoin());   // tirar do convite não desliga o robô
    }

    @Test
    void roboNoConviteSoParaQuemTemAFuncaoComPermissao() {
        eventoDaAna(true);
        assertThrows(app.ouvira.api.exception.NotFoundException.class, () -> service.inviteBot(7L, 9L, true));   // função desligada

        roboNoConviteLigado(false);
        assertThrows(app.ouvira.api.exception.ConflictException.class, () -> service.inviteBot(7L, 9L, true));   // sem a permissão
        assertNull(service.toggle(7L, 9L, null).botInvited());

        verify(provider, never()).setGuest(any(), any(), any(), anyBoolean());
    }

    @Test
    void roboNoConviteTambemNaReuniaoEmQueEConvidada() {
        roboNoConviteLigado(true);
        CalendarEvent ev = eventoDaAna(false);

        var response = service.inviteBot(7L, 9L, true);

        verify(provider).setGuest("access", "e1", "robo@exemplo.com", true);
        assertTrue(ev.isBotInvited());
        assertEquals(Boolean.TRUE, response.botInvited());
    }

    @Test
    void organizadorQueNaoDeixaConvidarRecusaComMensagemClara() {
        roboNoConviteLigado(true);
        CalendarEvent ev = eventoDaAna(false);
        org.mockito.Mockito.doThrow(new app.ouvira.api.provider.CalendarProvider.GuestInviteNotAllowedException())
                .when(provider).setGuest(any(), any(), any(), anyBoolean());

        var e = assertThrows(app.ouvira.api.exception.ConflictException.class, () -> service.inviteBot(7L, 9L, true));

        assertTrue(e.getMessage().contains("não deixa os convidados chamarem outras pessoas"));
        assertFalse(ev.isBotInvited());
    }

    @Test
    void googleRecusandoNaReuniaoDeOutraPessoaNaoPedeParaConectarDeNovo() {
        roboNoConviteLigado(true);
        eventoDaAna(false);
        org.mockito.Mockito.doThrow(new app.ouvira.api.exception.IntegrationProviderException(
                app.ouvira.api.exception.IntegrationProviderException.Kind.AUTH, "x"))
                .when(provider).setGuest(any(), any(), any(), anyBoolean());

        var e = assertThrows(app.ouvira.api.exception.ConflictException.class, () -> service.inviteBot(7L, 9L, true));
        assertTrue(e.getMessage().contains("é de outra pessoa"));
    }

    @Test
    void roboNaListaDeConvidadosNaoContaComoParticipante() {
        roboNoConviteLigado(true);
        when(connections.findById(3L)).thenReturn(Optional.of(conn));
        providerReturns(true, data("e1", MEET, false, new Attendee("ana@empresa.com", "Ana", true),
                new Attendee("robo@exemplo.com", null, false)));
        ArgumentCaptor<CalendarEvent> saved = ArgumentCaptor.forClass(CalendarEvent.class);

        service.sync(conn);

        verify(events).save(saved.capture());
        assertTrue(saved.getValue().isBotInvited());
        assertFalse(saved.getValue().isExternalGuests());
        assertFalse(saved.getValue().getAttendeesJson().contains("robo@"));
    }

    @Test
    void agendaPedeReconexaoSoParaQuemPodePorORoboEAindaNaoDeuAPermissao() {
        when(connections.findByOwnerId(7L)).thenReturn(List.of(conn));
        assertFalse(service.list(7L).get(0).needsEditScope());
        roboNoConviteLigado(false);
        assertTrue(service.list(7L).get(0).needsEditScope());
        when(provider.canEditEvents(any())).thenReturn(true);
        assertFalse(service.list(7L).get(0).needsEditScope());
    }

    CalendarEvent date(long id, String externalId, long startsInSeconds, String series) {
        CalendarEvent ev = new CalendarEvent(7L, 3L, externalId);
        ev.update("Daily", OffsetDateTime.ofInstant(NOW.plusSeconds(startsInSeconds), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(NOW.plusSeconds(startsInSeconds + 900), ZoneOffset.UTC),
                MEET, MeetingPlatform.MEET, "x@y.com", false, false, "[]");
        ev.setSeriesKey(series);
        ReflectionTestUtils.setField(ev, "id", id);
        return ev;
    }

    @Test
    void escolhaDaSerieValeParaTodasAsDatasMasADaDataVence() {
        CalendarEvent hoje = date(9L, "d1", 600, "daily");
        CalendarEvent amanha = date(10L, "d2", 86400, "daily");
        amanha.setAutoJoin(true);   // a pessoa já tinha ligado o robô só nesta data
        CalendarEvent ontem = date(11L, "d0", -86400, "daily");
        when(events.findByIdAndOwnerId(9L, 7L)).thenReturn(Optional.of(hoje));
        when(events.findByConnectionIdAndSeriesKey(3L, "daily")).thenReturn(List.of(ontem, hoje, amanha));
        when(seriesChoices.findById(new CalendarSeriesChoice.Key(3L, "daily"))).thenReturn(Optional.empty());
        when(bots.forEvent(anyLong())).thenReturn(Optional.empty());
        when(connections.findById(3L)).thenReturn(Optional.of(conn));

        var response = service.toggleSeries(7L, 9L, false);

        ArgumentCaptor<CalendarSeriesChoice> saved = ArgumentCaptor.forClass(CalendarSeriesChoice.class);
        verify(seriesChoices).save(saved.capture());
        assertFalse(saved.getValue().isAutoJoin());
        assertEquals(Boolean.FALSE, response.seriesAutoJoin());
        assertFalse(response.willJoin());
        assertNotNull(response.seriesId());
        assertEquals(Boolean.FALSE, amanha.getSeriesAutoJoin());
        assertEquals(Boolean.TRUE, amanha.effectiveChoice(), "a escolha da data vence a da série");
        verify(bots).reconcile(eq(hoje), eq(AutoJoinRule.TODAS), any());
        verify(bots).reconcile(eq(amanha), eq(AutoJoinRule.TODAS), any());
        verify(bots, never()).reconcile(eq(ontem), any(), any());
    }

    @Test
    void serieDeVoltaARegraGeralApagaAEscolha() {
        CalendarEvent hoje = date(9L, "d1", 600, "daily");
        hoje.setSeriesAutoJoin(false);
        CalendarSeriesChoice antes = new CalendarSeriesChoice(3L, "daily", false);
        when(events.findByIdAndOwnerId(9L, 7L)).thenReturn(Optional.of(hoje));
        when(events.findByConnectionIdAndSeriesKey(3L, "daily")).thenReturn(List.of(hoje));
        when(seriesChoices.findById(new CalendarSeriesChoice.Key(3L, "daily"))).thenReturn(Optional.of(antes));
        when(bots.forEvent(anyLong())).thenReturn(Optional.empty());
        when(connections.findById(3L)).thenReturn(Optional.of(conn));

        var response = service.toggleSeries(7L, 9L, null);

        verify(seriesChoices).delete(antes);
        assertNull(hoje.getSeriesAutoJoin());
        assertTrue(response.willJoin(), "volta a regra geral (TODAS)");
    }

    @Test
    void reuniaoAvulsaNaoTemEscolhaDeSerie() {
        when(events.findByIdAndOwnerId(9L, 7L)).thenReturn(Optional.of(date(9L, "d1", 600, null)));
        assertThrows(app.ouvira.api.exception.BadRequestException.class, () -> service.toggleSeries(7L, 9L, true));
        verifyNoInteractions(seriesChoices);
    }

    @Test
    void dataNovaDaSerieChegaComAEscolhaDaSerie() {
        when(seriesChoices.findByConnectionId(3L)).thenReturn(List.of(new CalendarSeriesChoice(3L, "daily", false)));
        EventData nova = new EventData("d9", "Daily", NOW.plusSeconds(600), NOW.plusSeconds(1500), MEET, "ana@empresa.com", true,
                List.of(), false, "daily");
        providerReturns(false, nova);

        service.sync(conn);

        ArgumentCaptor<CalendarEvent> c = ArgumentCaptor.forClass(CalendarEvent.class);
        verify(events).save(c.capture());
        assertEquals("daily", c.getValue().getSeriesKey());
        assertEquals(Boolean.FALSE, c.getValue().getSeriesAutoJoin());
        assertEquals(Boolean.FALSE, c.getValue().effectiveChoice());
    }

    @Test
    void seriesIdEOMesmoEmTodasAsDatasESemOIdDoFornecedor() {
        String a = CalendarService.seriesId(date(1L, "d1", 0, "daily"));
        assertEquals(a, CalendarService.seriesId(date(2L, "d2", 86400, "daily")));
        assertNotEquals(a, CalendarService.seriesId(date(3L, "d3", 0, "weekly")));
        assertFalse(a.contains("daily"));
        assertNull(CalendarService.seriesId(date(4L, "d4", 0, null)));
    }

    @Test
    void avisoDoGoogleSoVaiComOTokenDoCanal() {
        conn.setWatch("canal-1", "res", OffsetDateTime.ofInstant(NOW.plusSeconds(86400 * 3), ZoneOffset.UTC));
        when(connections.findByWatchId("canal-1")).thenReturn(Optional.of(conn));
        when(connections.findById(3L)).thenReturn(Optional.of(conn));
        providerReturns(false);

        service.handleGooglePush("canal-1", "token-errado", "exists");
        verify(provider, never()).sync(any(), any(), any(), any(), any());

        service.handleGooglePush("canal-1", service.pushToken(3L), "exists");
        verify(provider).sync(any(), any(), any(), any(), any());
    }

    @Test
    void avisoDeSyncInicialDoGoogleEIgnorado() {
        service.handleGooglePush("canal-1", service.pushToken(3L), "sync");
        verify(provider, never()).sync(any(), any(), any(), any(), any());
        verifyNoInteractions(connections);
    }

    @Test
    void conexaoIndisponivelSemVariaveisDeAmbiente() {
        when(provider.available()).thenReturn(false);
        assertThrows(app.ouvira.api.exception.IntegrationUnavailableException.class, () -> service.connectUrl(7L, "google"));
        when(provider.available()).thenReturn(true);
        when(provider.authorizationUrl(any(), any(), anyBoolean())).thenReturn("https://accounts.google.com/auth");
        assertEquals("https://accounts.google.com/auth", service.connectUrl(7L, "google").url());
    }

    @Test
    void callbackComStateInvalidoOuDeOutroTipoVoltaComErro() {
        String stateOutroTipo = states.issueRaw(7L, "CAL_OUTLOOK");
        assertEquals("https://app.test/app/agenda?tipo=google&status=erro", service.handleCallback("google", "code", stateOutroTipo, null));
        assertEquals("https://app.test/app/agenda?tipo=google&status=erro", service.handleCallback("google", "code", "lixo", null));
        verify(provider, never()).exchange(any(), any());
    }

    @Test
    void callbackBemSucedidoSalvaTokensCifradosESincroniza() {
        when(connections.findByOwnerIdAndProvider(7L, CalendarType.GOOGLE)).thenReturn(Optional.empty());
        when(connections.save(any())).thenAnswer(inv -> {
            CalendarConnection c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 3L);
            return c;
        });
        when(provider.exchange(any(), any())).thenReturn(new Tokens("acc", "ref", NOW.plusSeconds(3600), "scope", null));
        providerReturns(true, data("e1", MEET, false));
        String state = states.issueRaw(7L, "CAL_GOOGLE");

        String url = service.handleCallback("google", "code", state, null);

        assertEquals("https://app.test/app/agenda?tipo=google&status=ok", url);
        ArgumentCaptor<CalendarConnection> c = ArgumentCaptor.forClass(CalendarConnection.class);
        verify(connections, atLeastOnce()).save(c.capture());
        CalendarConnection saved = c.getAllValues().get(0);
        assertNotEquals("acc", saved.getAccessTokenEnc());
        verify(provider).exchange("code", "https://api.test/api/calendar/google/callback");
        verify(events).save(any());
    }

    @Test
    void usuarioNegouAcessoNaTelaDoGoogle() {
        String state = states.issueRaw(7L, "CAL_GOOGLE");
        assertEquals("https://app.test/app/agenda?tipo=google&status=negado", service.handleCallback("google", null, state, "access_denied"));
    }

    @Test
    void listaMostraAsAgendasEEsconderADemonstracaoDesligada() {
        when(connections.findByOwnerId(7L)).thenReturn(new ArrayList<>(List.of(conn)));
        var list = service.list(7L);
        assertEquals(2, list.size());
        assertEquals("google", list.get(0).tipo());
        assertTrue(list.get(0).connected());
        assertEquals("ana@empresa.com", list.get(0).accountEmail());
        assertFalse(list.get(1).connected(), "Outlook sem provider fica indisponível");
        assertFalse(list.get(1).available());
    }

    @Test
    void dizPorQueAAgendaEstaIndisponivel() {
        assertNull(service.unavailableReason(CalendarType.GOOGLE));
        assertTrue(service.unavailableReason(CalendarType.OUTLOOK).contains("sem integração"));

        when(provider.available()).thenReturn(false);
        assertTrue(service.unavailableReason(CalendarType.GOOGLE).contains("GOOGLE_OAUTH_CLIENT_ID"));

        when(provider.available()).thenReturn(true);
        CalendarService semChave = new CalendarService(List.of(provider), connections, events, seriesChoices, bots, invites, new TokenCipher("abc123"),
                states, new ObjectMapper(), Clock.fixed(NOW, ZoneOffset.UTC), mock(PlatformTransactionManager.class),
                "segredo-de-teste-com-mais-de-32-caracteres", "https://app.test", "https://api.test", 5);
        assertTrue(semChave.unavailableReason(CalendarType.GOOGLE).contains("INTEGRATIONS_ENC_KEY"));
        assertFalse(semChave.list(7L).get(0).available());
    }

    // ---- janela da leitura: a leitura parcial (syncToken, deltaLink) fica presa à janela da leitura completa ----

    CalendarService serviceEm(Instant agora) {
        return new CalendarService(List.of(provider), connections, events, seriesChoices, bots, invites, cipher, states, new ObjectMapper(),
                Clock.fixed(agora, ZoneOffset.UTC), mock(PlatformTransactionManager.class),
                "segredo-de-teste-com-mais-de-32-caracteres", "https://app.test", "https://api.test", 5);
    }

    /** Agenda como a dos provedores: sem token devolve o que cai na janela; com token, só o que mudou (nada). */
    void agendaCom(EventData... todos) {
        when(provider.refresh(any())).thenReturn(new Tokens("novo", null, NOW.plus(java.time.Duration.ofDays(365)), "scope", null));
        when(provider.sync(any(), any(), any(), any(), any())).thenAnswer(inv -> {
            if (inv.getArgument(1) != null) return new SyncResult(List.of(), "NEXT", false, null);
            Instant from = inv.getArgument(2);
            Instant to = inv.getArgument(3);
            return new SyncResult(java.util.Arrays.stream(todos).filter(e -> e.endsAt().isAfter(from) && e.startsAt().isBefore(to)).toList(),
                    "NEXT", true, null);
        });
    }

    static EventData em(String id, Instant start) {
        return new EventData(id, "Reunião " + id, start, start.plusSeconds(1800), MEET, "ana@empresa.com", true, List.of(), false);
    }

    @Test
    void reuniaoQueEstavaAlemDaJanelaApareceQuandoOsDiasPassam() {
        Instant longe = NOW.plus(java.time.Duration.ofDays(60));
        agendaCom(em("longe", longe));

        service.sync(conn);
        verify(events, never()).save(any());

        // nos dias seguintes a pessoa não mexe na reunião: a leitura parcial não traz nada
        for (int dia = 1; dia <= 50; dia++) serviceEm(NOW.plus(java.time.Duration.ofDays(dia))).sync(conn);

        verify(events, atLeastOnce()).save(argThat(e -> "longe".equals(e.getExternalId())));
    }

    @Test
    void leituraCompletaSoUmaVezPorDia() {
        agendaCom();
        for (int minutos = 0; minutos < 24 * 60; minutos += 5) serviceEm(NOW.plusSeconds(minutos * 60L)).sync(conn);
        verify(provider, times(1)).sync(any(), isNull(), any(), any(), any());

        serviceEm(NOW.plus(java.time.Duration.ofHours(25))).sync(conn);
        verify(provider, times(2)).sync(any(), isNull(), any(), any(), any());
    }

    @Test
    void leituraCompletaMantemAEscolhaDoEventoESoApagaDentroDaJanela() {
        CalendarEvent escolhido = date(60L, "e1", 600, "daily");
        escolhido.setAutoJoin(false);
        CalendarEvent alem = date(61L, "alem", 90L * 86400, null);   // chegou por uma leitura parcial, fora da janela
        alem.setAutoJoin(true);
        when(events.findByConnectionIdAndExternalId(3L, "e1")).thenReturn(Optional.of(escolhido));
        when(events.findByConnectionId(3L)).thenReturn(List.of(escolhido, alem));
        agendaCom(em("e1", NOW.plusSeconds(600)));

        service.sync(conn);

        verify(events).save(same(escolhido));   // atualiza a mesma linha: a sessão do robô continua ligada a ela
        assertEquals(Boolean.FALSE, escolhido.getAutoJoin());
        verify(events, never()).delete(any());
        verify(bots, never()).cancelForEvent(anyLong(), any());
    }

    @Test
    void falhaNaLeituraCompletaNaoContaComoFeita() {
        when(provider.sync(any(), any(), any(), any(), any()))
                .thenThrow(new app.ouvira.api.exception.IntegrationProviderException(
                        app.ouvira.api.exception.IntegrationProviderException.Kind.FAILED, "x"));
        assertThrows(RuntimeException.class, () -> service.sync(conn));
        reset(provider);
        when(provider.type()).thenReturn(CalendarType.GOOGLE);
        agendaCom();
        conn.setSyncToken("VELHO");

        service.sync(conn);

        verify(provider).sync(any(), isNull(), any(), any(), any());
    }
}
