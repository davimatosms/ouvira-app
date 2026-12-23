package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.BotInternalDtos;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.model.AutoJoinRule;
import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.BotStatus;
import app.ouvira.api.model.CalendarEvent;
import app.ouvira.api.model.MeetingPlatform;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.BotSettingsRepository;
import app.ouvira.api.repository.CalendarEventRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.MeetingTeamRepository;
import app.ouvira.api.repository.TeamMemberRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

class BotServiceTest {

    static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
    static final OffsetDateTime T0 = NOW.atOffset(ZoneOffset.UTC);
    static final String MEET = "https://meet.google.com/abc-defg-hij";

    BotSessionRepository sessions = mock(BotSessionRepository.class);
    BotSettingsRepository settings = mock(BotSettingsRepository.class);
    CalendarEventRepository events = mock(CalendarEventRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    MeetingService meetingService = mock(MeetingService.class);
    UploadService uploads = mock(UploadService.class);
    UsageService usage = mock(UsageService.class);
    TeamMemberRepository teamMembers = mock(TeamMemberRepository.class);
    MeetingTeamRepository meetingTeams = mock(MeetingTeamRepository.class);
    PlanService plans = mock(PlanService.class);
    JobQueueRepository jobs = mock(JobQueueRepository.class);
    BotService bots;

    @BeforeEach
    void setUp() {
        bots = service(2);
        when(plans.monthlyMinutes(anyLong())).thenReturn(300);
        when(sessions.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(settings.findById(anyLong())).thenReturn(Optional.empty());
        when(sessions.findFirstByCalendarEventIdAndStatusNot(any(), any())).thenReturn(Optional.empty());
        when(sessions.findHostCandidates(any(), anyCollection(), any(), any())).thenReturn(List.of());
        when(sessions.findByHostSessionId(any())).thenReturn(List.of());
        ZoneId sp = ZoneId.of("America/Sao_Paulo");
        when(usage.sameDay(any(), any())).thenAnswer(i -> i.<OffsetDateTime>getArgument(0).atZoneSameInstant(sp).toLocalDate()
                .equals(i.<OffsetDateTime>getArgument(1).atZoneSameInstant(sp).toLocalDate()));
    }

    BotService service(int maxConcurrent) {
        return new BotService(sessions, settings, events, meetings, meetingService, uploads, usage, plans, jobs, teamMembers, meetingTeams,
                new ObjectMapper(), Clock.fixed(NOW, ZoneOffset.UTC), mock(PlatformTransactionManager.class),
                maxConcurrent, 60, 15, 3, 5, 240, 10, 90, "");
    }

    @Test
    void emailDoConviteVemDaConfiguracaoOuFicaNulo() {
        assertNull(service(2).settings(1L).inviteEmail());
        BotService comEmail = new BotService(sessions, settings, events, meetings, meetingService, uploads, usage, plans, jobs, teamMembers, meetingTeams,
                new ObjectMapper(), Clock.fixed(NOW, ZoneOffset.UTC), mock(PlatformTransactionManager.class),
                2, 60, 15, 3, 5, 240, 10, 90, " robo@exemplo.com ");
        assertEquals("robo@exemplo.com", comEmail.settings(1L).inviteEmail());
    }

    static CalendarEvent event(long id, long owner, MeetingPlatform platform, String url, Duration startsIn, boolean organizer, boolean external) {
        CalendarEvent e = new CalendarEvent(owner, 1L, "ext-" + id);
        e.update("Daily", T0.plus(startsIn), T0.plus(startsIn).plusMinutes(30), url, platform, "org@x.com", organizer, external, "[]");
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    static BotSession session(long id, long owner, BotStatus status, Duration runIn) {
        BotSession s = new BotSession(owner, MeetingPlatform.MEET, MEET, "MEET:abc-defg-hij", "Daily", T0.plus(runIn).plusSeconds(60),
                T0.plus(runIn).plusMinutes(31), T0.plus(runIn), false);
        ReflectionTestUtils.setField(s, "id", id);
        ReflectionTestUtils.setField(s, "status", status);
        return s;
    }

    BotSession saved() {
        ArgumentCaptor<BotSession> c = ArgumentCaptor.forClass(BotSession.class);
        verify(sessions).save(c.capture());
        return c.getValue();
    }

    // ---- agendador ----

    @Test
    void criaAsessaoUmMinutoAntesDoInicio() {
        CalendarEvent ev = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(10), true, false);
        when(events.findByEndsAtAfterAndStartsAtBefore(any(), any())).thenReturn(List.of(ev));

        assertEquals(1, bots.scheduleUpcoming());

        BotSession s = saved();
        assertEquals(BotStatus.AGENDADO, s.getStatus());
        assertEquals(ev.getStartsAt().minusSeconds(60), s.getRunAt());
        assertEquals("MEET:abc-defg-hij", s.getMeetingKey());
        assertNull(s.getHostSessionId());
        assertEquals(1L, s.getCalendarEventId());
        assertTrue(s.getStatusTimeline().contains("AGENDADO"));
    }

    @Test
    void reuniaoJaEmAndamentoEntraAgora() {
        CalendarEvent ev = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(-5), true, false);
        when(events.findByEndsAtAfterAndStartsAtBefore(any(), any())).thenReturn(List.of(ev));
        bots.scheduleUpcoming();
        assertEquals(T0, saved().getRunAt());
    }

    @Test
    void naoAgendaAntesDaJanela() {
        CalendarEvent ev = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofHours(2), true, false);
        bots.reconcile(ev, AutoJoinRule.TODAS, T0);
        verify(sessions, never()).save(any());
    }

    @Test
    void regraOrganizoSoEntraNasQueEleOrganiza() {
        CalendarEvent minha = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(5), true, false);
        CalendarEvent outra = event(2, 7, MeetingPlatform.MEET, "https://meet.google.com/zzz-zzzz-zzz", Duration.ofMinutes(5), false, false);
        bots.reconcile(outra, AutoJoinRule.ORGANIZO, T0);
        verify(sessions, never()).save(any());
        bots.reconcile(minha, AutoJoinRule.ORGANIZO, T0);
        verify(sessions).save(any());
    }

    @Test
    void regraExternosExigeConvidadoDeFora() {
        CalendarEvent interna = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(5), true, false);
        CalendarEvent comCliente = event(2, 7, MeetingPlatform.TEAMS, "https://teams.microsoft.com/l/meetup-join/19%3ax/0", Duration.ofMinutes(5), false, true);
        bots.reconcile(interna, AutoJoinRule.EXTERNOS, T0);
        verify(sessions, never()).save(any());
        bots.reconcile(comCliente, AutoJoinRule.EXTERNOS, T0);
        assertEquals(MeetingPlatform.TEAMS, saved().getPlatform());
    }

    @Test
    void regraNenhumaSoEntraComEscolhaNoEvento() {
        CalendarEvent ev = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(5), true, false);
        bots.reconcile(ev, AutoJoinRule.NENHUMA, T0);
        verify(sessions, never()).save(any());
        ev.setAutoJoin(true);   // "Ouvira entra" neste evento
        bots.reconcile(ev, AutoJoinRule.NENHUMA, T0);
        verify(sessions).save(any());
    }

    @Test
    void escolhaDoEventoVenceARegraENaoEntraCancelaASessao() {
        CalendarEvent ev = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(5), true, false);
        ev.setAutoJoin(false);
        BotSession existing = session(5, 7, BotStatus.AGENDADO, Duration.ofMinutes(4));
        ReflectionTestUtils.setField(existing, "calendarEventId", 1L);
        when(sessions.findFirstByCalendarEventIdAndStatusNot(1L, BotStatus.CANCELADO)).thenReturn(Optional.of(existing));

        bots.reconcile(ev, AutoJoinRule.TODAS, T0);

        assertEquals(BotStatus.CANCELADO, existing.getStatus());
    }

    @Test
    void zoomNaoEntra() {
        CalendarEvent ev = event(1, 7, MeetingPlatform.ZOOM, "https://us02web.zoom.us/j/81234567890", Duration.ofMinutes(5), true, false);
        ev.setAutoJoin(true);
        bots.reconcile(ev, AutoJoinRule.TODAS, T0);
        verify(sessions, never()).save(any());
    }

    @Test
    void horarioMudouReagendaASessao() {
        CalendarEvent ev = event(1, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(10), true, false);
        BotSession existing = session(5, 7, BotStatus.AGENDADO, Duration.ofMinutes(4));
        when(sessions.findFirstByCalendarEventIdAndStatusNot(1L, BotStatus.CANCELADO)).thenReturn(Optional.of(existing));
        bots.reconcile(ev, AutoJoinRule.TODAS, T0);
        assertEquals(ev.getStartsAt().minusSeconds(60), existing.getRunAt());
    }

    // ---- deduplicação ----

    @Test
    void duasPessoasNaMesmaSalaGeramUmSoRobo() {
        BotSession host = session(10, 1, BotStatus.AGENDADO, Duration.ofMinutes(4));
        when(sessions.findHostCandidates(eq("MEET:abc-defg-hij"), anyCollection(), any(), any())).thenReturn(List.of(host));
        CalendarEvent ev = event(2, 8, MeetingPlatform.MEET, MEET, Duration.ofMinutes(5), true, false);

        bots.reconcile(ev, AutoJoinRule.TODAS, T0);

        BotSession follower = saved();
        assertEquals(10L, follower.getHostSessionId(), "a segunda pessoa só acompanha a sessão da primeira");
        assertEquals(8L, follower.getOwnerId());
        assertTrue(follower.getDetail().contains("Outra pessoa do Ouvira"));
    }

    @Test
    void mesmaPessoaNaoCriaDuasSessoesParaAMesmaSala() {
        BotSession mine = session(10, 8, BotStatus.AGENDADO, Duration.ofMinutes(4));
        when(sessions.findHostCandidates(any(), anyCollection(), any(), any())).thenReturn(List.of(mine));
        bots.reconcile(event(2, 8, MeetingPlatform.MEET, MEET, Duration.ofMinutes(5), true, false), AutoJoinRule.TODAS, T0);
        verify(sessions, never()).save(any());
    }

    @Test
    void seOQueChamouORoboDesisteQuemAcompanhavaAssume() {
        BotSession host = session(10, 1, BotStatus.AGENDADO, Duration.ofMinutes(4));
        BotSession f1 = session(11, 2, BotStatus.AGENDADO, Duration.ofMinutes(4));
        BotSession f2 = session(12, 3, BotStatus.AGENDADO, Duration.ofMinutes(4));
        f1.setHostSessionId(10L);
        f2.setHostSessionId(10L);
        when(sessions.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(host));
        when(sessions.findByHostSessionId(10L)).thenReturn(List.of(f1, f2));

        bots.cancel(1, 10);

        assertEquals(BotStatus.CANCELADO, host.getStatus());
        assertNull(f1.getHostSessionId(), "o primeiro seguidor vira quem roda o robô");
        assertEquals(11L, f2.getHostSessionId());
    }

    // ---- fila e limite de robôs ----

    @Test
    void entregaASessaoVencidaERegistraEntrando() {
        BotSession s = session(5, 7, BotStatus.AGENDADO, Duration.ofSeconds(-5));
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s));
        when(sessions.countByStatusIn(any())).thenReturn(1L);
        when(usage.secondsCommittedThisMonth(7)).thenReturn(0L);

        Optional<BotInternalDtos.Claim> claim = bots.claim();

        assertTrue(claim.isPresent());
        assertEquals(5L, claim.get().sessionId());
        assertEquals("MEET", claim.get().platform());
        assertEquals("Ouvira Notetaker", claim.get().botName());
        assertEquals(BotStatus.ENTRANDO, s.getStatus());
        assertNotNull(s.getClaimedAt());
    }

    @Test
    void comOLimiteCheioEspeiraVagaDentroDaTolerancia() {
        BotSession s = session(5, 7, BotStatus.AGENDADO, Duration.ofSeconds(-30));
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s));
        when(sessions.countByStatusIn(any())).thenReturn(2L);

        assertTrue(bots.claim().isEmpty());
        assertEquals(BotStatus.AGENDADO, s.getStatus(), "continua na fila esperando uma vaga");
    }

    @Test
    void passandoDaToleranciaAPessoaRecebeOAvisoClaro() {
        BotSession s = session(5, 7, BotStatus.AGENDADO, Duration.ofMinutes(-4));
        BotSession follower = session(6, 8, BotStatus.AGENDADO, Duration.ofMinutes(-4));
        follower.setHostSessionId(5L);
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s), Optional.empty());
        when(sessions.countByStatusIn(any())).thenReturn(2L);
        when(sessions.findByHostSessionId(5L)).thenReturn(List.of(follower));

        assertTrue(bots.claim().isEmpty());

        assertEquals(BotStatus.LIMITE, s.getStatus());
        assertTrue(s.getDetail().contains("robôs do Ouvira estavam ocupados"));
        assertTrue(s.getDetail().contains("extensão"));
        assertEquals(BotStatus.LIMITE, follower.getStatus(), "quem acompanhava recebe o mesmo aviso");
    }

    @Test
    void limiteConfiguravelValeNaEntrega() {
        BotService tres = service(3);
        BotSession s = session(5, 7, BotStatus.AGENDADO, Duration.ofSeconds(-5));
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s));
        when(sessions.countByStatusIn(any())).thenReturn(2L);   // 2 de 3: ainda cabe
        assertTrue(tres.claim().isPresent());
    }

    @Test
    void semMinutosNoMesNaoEntra() {
        BotSession s = session(5, 7, BotStatus.AGENDADO, Duration.ofSeconds(-5));
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s), Optional.empty());
        when(usage.secondsCommittedThisMonth(7)).thenReturn(600L * 60);

        assertTrue(bots.claim().isEmpty());
        assertEquals(BotStatus.LIMITE, s.getStatus());
        assertEquals(BotService.MONTH_NOTICE.formatted(300), s.getDetail());
    }

    @Test
    void filaVazia() {
        when(sessions.lockNextDue(any())).thenReturn(Optional.empty());
        assertTrue(bots.claim().isEmpty());
    }

    // ---- status do robô ----

    @Test
    void statusDoRoboAtualizaALinhaDoTempoEPedeParadaSeACancelou() {
        BotSession s = session(5, 7, BotStatus.ENTRANDO, Duration.ofSeconds(-5));
        when(sessions.findById(5L)).thenReturn(Optional.of(s));

        assertFalse(bots.report(5, "SALA_DE_ESPERA", null).stop());
        assertEquals(BotStatus.SALA_DE_ESPERA, s.getStatus());
        assertFalse(bots.report(5, "GRAVANDO", null).stop());
        assertNotNull(s.getJoinedAt());
        assertTrue(s.getStatusTimeline().contains("SALA_DE_ESPERA") && s.getStatusTimeline().contains("GRAVANDO"));

        ReflectionTestUtils.setField(s, "status", BotStatus.CANCELADO);
        assertTrue(bots.report(5, "GRAVANDO", null).stop());
    }

    @Test
    void naoAdmitidoGuardaOAvisoEEncerra() {
        BotSession s = session(5, 7, BotStatus.SALA_DE_ESPERA, Duration.ofSeconds(-5));
        when(sessions.findById(5L)).thenReturn(Optional.of(s));
        assertTrue(bots.report(5, "NAO_ADMITIDO", null).stop());
        assertEquals(BotStatus.NAO_ADMITIDO, s.getStatus());
        assertTrue(s.getDetail().contains("admitiu"));
        assertNotNull(s.getLeftAt());
    }

    @Test
    void statusInvalidoDoRoboERecusado() {
        when(sessions.findById(5L)).thenReturn(Optional.of(session(5, 7, BotStatus.ENTRANDO, Duration.ZERO)));
        assertThrows(BadRequestException.class, () -> bots.report(5, "PROCESSANDO", null));
        assertThrows(BadRequestException.class, () -> bots.report(5, "qualquer", null));
    }

    // ---- áudio ----

    @Test
    void audioEntraNoCaminhoDoUploadComOrigemRobo() {
        BotSession s = session(5, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-30));
        when(sessions.findById(5L)).thenReturn(Optional.of(s));
        MockMultipartFile file = new MockMultipartFile("file", "reuniao.webm", "audio/webm", new byte[] {1, 2, 3});
        when(uploads.uploadFromBot(7L, file, "Daily", "bot_meet")).thenReturn(new QueueResponse(new java.util.UUID(0, 99L), "QUEUED", 1, "em breve"));
        when(meetings.findIdByPublicId(new java.util.UUID(0, 99L))).thenReturn(Optional.of(99L));

        BotInternalDtos.AudioReceipt receipt = bots.receiveAudio(5, file);

        assertEquals(99L, receipt.meetingId());
        assertEquals(99L, s.getMeetingId());
        assertEquals(BotStatus.PROCESSANDO, s.getStatus());
    }

    @Test
    void audioDepoisDeUmErroMantemOMotivoAoProcessar() {
        BotSession s = session(5, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-30));
        when(sessions.findById(5L)).thenReturn(Optional.of(s));
        String motivo = "O robô gravou, mas não chegou som da reunião. Use a extensão nesta reunião.";
        bots.report(5, "ERRO", motivo);
        assertEquals(BotStatus.ERRO, s.getStatus());
        MockMultipartFile file = new MockMultipartFile("file", "reuniao.webm", "audio/webm", new byte[] {1, 2, 3});
        when(uploads.uploadFromBot(7L, file, "Daily", "bot_meet")).thenReturn(new QueueResponse(new java.util.UUID(0, 99L), "QUEUED", 1, "em breve"));
        when(meetings.findIdByPublicId(new java.util.UUID(0, 99L))).thenReturn(Optional.of(99L));

        bots.receiveAudio(5, file);

        assertEquals(BotStatus.PROCESSANDO, s.getStatus());
        assertEquals(motivo, s.getDetail(), "o motivo do erro continua visível enquanto processa");
    }

    @Test
    void audioSemErroAntesProcessaSemMotivo() {
        BotSession s = session(5, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-30));
        when(sessions.findById(5L)).thenReturn(Optional.of(s));
        MockMultipartFile file = new MockMultipartFile("file", "reuniao.webm", "audio/webm", new byte[] {1, 2, 3});
        when(uploads.uploadFromBot(7L, file, "Daily", "bot_meet")).thenReturn(new QueueResponse(new java.util.UUID(0, 99L), "QUEUED", 1, "em breve"));
        when(meetings.findIdByPublicId(new java.util.UUID(0, 99L))).thenReturn(Optional.of(99L));

        bots.receiveAudio(5, file);

        assertEquals(BotStatus.PROCESSANDO, s.getStatus());
        assertNull(s.getDetail());
    }

    @Test
    void audioDeSessaoCanceladaOuDeOptOutEhRecusado() {
        BotSession s = session(5, 7, BotStatus.OPT_OUT, Duration.ZERO);
        when(sessions.findById(5L)).thenReturn(Optional.of(s));
        assertThrows(app.ouvira.api.exception.ConflictException.class,
                () -> bots.receiveAudio(5, new MockMultipartFile("file", "a.webm", "audio/webm", new byte[] {1})));
        verifyNoInteractions(uploads);
    }

    @Test
    void removidoDaChamadaNaoGuardaNadaERecusaOAudio() {
        BotSession s = session(5, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-10));
        when(sessions.findById(5L)).thenReturn(Optional.of(s));

        assertTrue(bots.report(5, "REMOVIDO", "O Ouvira foi removido da chamada.").stop());
        assertEquals(BotStatus.REMOVIDO, s.getStatus());
        assertEquals(BotService.REMOVED_NOTICE, s.getDetail());

        assertThrows(app.ouvira.api.exception.ConflictException.class,
                () -> bots.receiveAudio(5, new MockMultipartFile("file", "a.webm", "audio/webm", new byte[] {1})));
        verifyNoInteractions(uploads);
    }

    // ---- opt-out ----

    @Test
    void optOutApagaAReuniaoInteiraEMarcaTodasAsSessoes() {
        BotSession host = session(5, 7, BotStatus.PROCESSANDO, Duration.ofMinutes(-30));
        host.setMeetingId(99L);
        BotSession follower = session(6, 8, BotStatus.PROCESSANDO, Duration.ofMinutes(-30));
        follower.setHostSessionId(5L);
        follower.setMeetingId(99L);
        when(sessions.findById(5L)).thenReturn(Optional.of(host));
        when(sessions.findByHostSessionId(5L)).thenReturn(List.of(follower));

        bots.optOut(5);

        verify(meetingService).delete(7L, 99L);
        verify(meetingService, never()).delete(eq(8L), anyLong());
        assertEquals(BotStatus.OPT_OUT, host.getStatus());
        assertEquals(BotStatus.OPT_OUT, follower.getStatus());
        assertNull(host.getMeetingId());
        assertNull(follower.getMeetingId());
        assertTrue(host.getDetail().contains("Nada desta reunião foi guardado"));
    }

    @Test
    void optOutAntesDoUploadNaoTemReuniaoParaApagar() {
        BotSession host = session(5, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-30));
        when(sessions.findById(5L)).thenReturn(Optional.of(host));
        bots.optOut(5);
        verifyNoInteractions(meetingService);
        assertEquals(BotStatus.OPT_OUT, host.getStatus());
    }

    // ---- enviar robô agora ----

    @Test
    void enviarRoboAgoraCriaSessaoManualImediata() {
        var response = bots.join(7, "  https://meet.google.com/abc-defg-hij?authuser=0 ");
        BotSession s = saved();
        assertTrue(s.isManual());
        assertEquals(T0, s.getRunAt());
        assertEquals("MEET", response.platform());
        assertEquals("AGENDADO", response.status());
    }

    @Test
    void enviarRoboAgoraLigaAoEventoDaAgendaComOMesmoLink() {
        CalendarEvent longe = event(40, 7, MeetingPlatform.MEET, MEET, Duration.ofHours(3), true, false);
        CalendarEvent outraSala = event(41, 7, MeetingPlatform.MEET, "https://meet.google.com/zzz-zzzz-zzz", Duration.ofMinutes(-5), true, false);
        CalendarEvent agora = event(42, 7, MeetingPlatform.MEET, MEET + "?authuser=1", Duration.ofMinutes(-10), true, false);
        when(events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(7L, T0.minusMinutes(15))).thenReturn(List.of(agora, outraSala, longe));

        bots.join(7, MEET);

        BotSession s = saved();
        assertEquals(42L, s.getCalendarEventId());
        assertEquals("Daily", s.getTitle());
        assertTrue(s.isManual());
        assertEquals(T0, s.getRunAt());
        assertEquals(agora.getEndsAt(), s.getEndsAt());   // a gravação e a reserva vão até o fim do evento (#506)
    }

    @Test
    void enviarRoboAgoraDeNovoDepoisQueORoboDaAgendaFalhouNaoRepeteOEvento() {
        CalendarEvent agora = event(42, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(-40), true, false);
        when(events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(7L, T0.minusMinutes(15))).thenReturn(List.of(agora));
        BotSession falhou = new BotSession(7L, MeetingPlatform.MEET, MEET, "MEET:abc-defg-hij", "Daily", T0.minusMinutes(40), null, T0.minusMinutes(41), false);
        falhou.moveTo(BotStatus.ERRO, null, "[]", T0.minusMinutes(30));
        falhou.setCalendarEventId(42L);
        when(sessions.findFirstByCalendarEventIdAndStatusNot(42L, BotStatus.CANCELADO)).thenReturn(Optional.of(falhou));

        bots.join(7, MEET);

        BotSession s = saved();
        assertNull(s.getCalendarEventId());   // não quebra o índice único do evento
        assertEquals("Daily", s.getTitle());
        assertTrue(s.isManual());
    }

    @Test
    void enviarRoboAgoraGuardaOsEmailsInformadosSemRepetir() {
        bots.join(7, MEET, List.of("Ana.Souza@Cliente.com", "bruno@cliente.com", "ana.souza@cliente.com"));

        BotSession s = saved();
        assertNull(s.getCalendarEventId());
        assertEquals("[{\"email\":\"ana.souza@cliente.com\",\"name\":null,\"self\":false},"
                + "{\"email\":\"bruno@cliente.com\",\"name\":null,\"self\":false}]", s.getInvitedJson());
    }

    @Test
    void novaTentativaDepoisDaFalhaLevaOsConvidadosDoEvento() {
        CalendarEvent agora = event(42, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(-40), true, false);
        ReflectionTestUtils.setField(agora, "attendeesJson", "[{\"email\":\"ana@cliente.com\",\"name\":\"Ana Souza\",\"self\":false}]");
        when(events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(7L, T0.minusMinutes(15))).thenReturn(List.of(agora));
        BotSession falhou = new BotSession(7L, MeetingPlatform.MEET, MEET, "MEET:abc-defg-hij", "Daily", T0.minusMinutes(40), null, T0.minusMinutes(41), false);
        falhou.moveTo(BotStatus.ERRO, null, "[]", T0.minusMinutes(30));
        when(sessions.findFirstByCalendarEventIdAndStatusNot(42L, BotStatus.CANCELADO)).thenReturn(Optional.of(falhou));

        bots.join(7, MEET, List.of("bruno@cliente.com"));

        BotSession s = saved();
        assertNull(s.getCalendarEventId());
        assertEquals("[{\"email\":\"ana@cliente.com\",\"name\":\"Ana Souza\",\"self\":false},"
                + "{\"email\":\"bruno@cliente.com\",\"name\":null,\"self\":false}]", s.getInvitedJson());
    }

    @Test
    void enviarRoboAgoraSemEventoParecidoFicaSemAgenda() {
        CalendarEvent longe = event(40, 7, MeetingPlatform.MEET, MEET, Duration.ofHours(3), true, false);
        when(events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(7L, T0.minusMinutes(15))).thenReturn(List.of(longe));

        bots.join(7, MEET);

        BotSession s = saved();
        assertNull(s.getCalendarEventId());
        assertEquals("Reunião no Google Meet", s.getTitle());
    }

    @Test
    void agendaNaoCancelaRoboEnviadoAgora() {
        CalendarEvent ev = event(42, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(5), false, false);
        BotSession manual = new BotSession(7L, MeetingPlatform.MEET, MEET, "MEET:abc-defg-hij", "Daily", T0, null, T0, true);
        manual.moveTo(BotStatus.AGENDADO, null, "[]", T0);
        manual.setCalendarEventId(42L);
        when(sessions.findFirstByCalendarEventIdAndStatusNot(eq(42L), any())).thenReturn(Optional.of(manual));

        bots.reconcile(ev, AutoJoinRule.NENHUMA, T0);

        assertEquals(BotStatus.AGENDADO, manual.getStatus());
    }

    @Test
    void enviarRoboAgoraRecusaZoomELinkQueNaoEReuniao() {
        BadRequestException zoom = assertThrows(BadRequestException.class, () -> bots.join(7, "https://us02web.zoom.us/j/81234567890"));
        assertTrue(zoom.getMessage().contains("Zoom"));
        assertThrows(BadRequestException.class, () -> bots.join(7, "https://exemplo.com/sala"));
        assertThrows(BadRequestException.class, () -> bots.join(7, "entre em https://meet.google.com/abc-defg-hij agora"));
    }

    // ---- limpeza ----

    @Test
    void roboQuePararDeDarSinalViraErro() {
        BotSession s = session(5, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-30));
        when(sessions.findStale(any(), any())).thenReturn(List.of(s));
        assertEquals(1, bots.sweep());
        assertEquals(BotStatus.ERRO, s.getStatus());
        assertTrue(s.getDetail().contains("parou de responder"));
    }

    // ---- limites de minutos ----

    /** Uma sessão na vez de entrar, sem fim de evento (o teto seria o do robô), com o que a pessoa já usou. */
    private BotSession naVez(int planoMin, int usadosNoMes, int usadosHoje) {
        BotSession s = session(5, 7, BotStatus.AGENDADO, Duration.ofSeconds(-5));
        ReflectionTestUtils.setField(s, "endsAt", null);
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s), Optional.empty());
        when(plans.monthlyMinutes(7)).thenReturn(planoMin);
        when(usage.secondsCommittedThisMonth(7)).thenReturn(usadosNoMes * 60L);
        when(usage.secondsEnqueuedOn(eq(7L), any())).thenReturn(usadosHoje * 60L);
        return s;
    }

    @Test
    void gratisSemSaldoNoMesNaoEntra() {
        BotSession s = naVez(300, 300, 0);
        assertTrue(bots.claim().isEmpty());
        assertEquals(BotStatus.LIMITE, s.getStatus());
        assertEquals(BotService.MONTH_NOTICE.formatted(300), s.getDetail());
    }

    @Test
    void proComOMesmoUsoEntra() {
        naVez(1800, 300, 0);
        assertEquals(90, bots.claim().orElseThrow().maxMinutes());
    }

    @Test
    void semSaldoNoDiaNaoEntra() {
        BotSession s = naVez(300, 0, 90);
        assertTrue(bots.claim().isEmpty());
        assertEquals(BotStatus.LIMITE, s.getStatus());
        assertEquals(BotService.DAY_NOTICE.formatted(90), s.getDetail());
    }

    @Test
    void saldoParcialLimitaADuracaoEAnotaOMotivo() {
        BotSession s = naVez(300, 260, 0);
        assertEquals(40, bots.claim().orElseThrow().maxMinutes());
        assertTrue(s.getStatusTimeline().contains("\"maxMinutes\":40,\"cap\":\"MES\""));
    }

    @Test
    void semLimiteDeSaldoValeOTetoDoPipelineComFolga() {
        BotSession s = session(5, 7, BotStatus.AGENDADO, Duration.ofSeconds(-5));
        ReflectionTestUtils.setField(s, "endsAt", null);
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s));
        BotService semTetoDiario = new BotService(sessions, settings, events, meetings, meetingService, uploads, usage, plans, jobs,
                teamMembers, meetingTeams, new ObjectMapper(), Clock.fixed(NOW, ZoneOffset.UTC), mock(PlatformTransactionManager.class),
                2, 60, 15, 3, 5, 240, 10, 1000, "");
        assertEquals(118, semTetoDiario.claim().orElseThrow().maxMinutes());
    }

    @Test
    void outraReuniaoNoRoboReservaOSaldo() {
        BotSession outra = session(4, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-10));
        ReflectionTestUtils.setField(outra, "statusTimeline", "[{\"status\":\"ENTRANDO\",\"maxMinutes\":60}]");
        ReflectionTestUtils.setField(outra, "endsAt", outra.getStartsAt().plusMinutes(60));
        when(sessions.findByOwnerIdAndStatusInAndHostSessionIdIsNull(7L, BotStatus.ACTIVE)).thenReturn(List.of(outra));
        naVez(300, 0, 0);
        assertEquals(30, bots.claim().orElseThrow().maxMinutes()); // 90 do dia menos os 60 da outra
    }

    @Test
    void saldoTodoReservadoNaoEntra() {
        BotSession outra = session(4, 7, BotStatus.GRAVANDO, Duration.ofMinutes(-10));
        ReflectionTestUtils.setField(outra, "statusTimeline", "[{\"status\":\"ENTRANDO\",\"maxMinutes\":90}]");
        ReflectionTestUtils.setField(outra, "endsAt", outra.getStartsAt().plusMinutes(90));
        when(sessions.findByOwnerIdAndStatusInAndHostSessionIdIsNull(7L, BotStatus.ACTIVE)).thenReturn(List.of(outra));
        BotSession s = naVez(300, 0, 0);
        assertTrue(bots.claim().isEmpty());
        assertEquals(BotService.RESERVED_NOTICE, s.getDetail());
    }

    // ---- duas reuniões, mínimo para entrar, virada do dia e acompanhante (parecer do QA no #507) ----

    /** Entrega uma reunião de {@code dura} minutos (null = sem fim) que começa {@code comeca} minutos depois de agora. */
    private BotInternalDtos.Claim entrega(BotSession s) {
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s), Optional.empty());
        return bots.claim().orElse(null);
    }

    private static BotSession reuniao(long id, long owner, int comeca, Integer dura) {
        BotSession s = session(id, owner, BotStatus.AGENDADO, Duration.ofSeconds(-5));
        ReflectionTestUtils.setField(s, "startsAt", T0.plusMinutes(comeca));
        ReflectionTestUtils.setField(s, "endsAt", dura == null ? null : T0.plusMinutes(comeca + dura));
        return s;
    }

    /** A entrou no começo dela, {@code haMinutos} atrás, e segue no robô. */
    private BotSession emAndamento(Integer dura, int haMinutos) {
        BotSession a = reuniao(1, 7, 1, dura);
        entrega(a);
        OffsetDateTime comeco = T0.minusMinutes(haMinutos);
        ReflectionTestUtils.setField(a, "startsAt", comeco);
        ReflectionTestUtils.setField(a, "endsAt", dura == null ? null : comeco.plusMinutes(dura));
        a.moveTo(BotStatus.GRAVANDO, null, a.getStatusTimeline(), comeco);
        a.heartbeat(T0); // segue dando sinal de vida
        when(sessions.findByOwnerIdAndStatusInAndHostSessionIdIsNull(7L, BotStatus.ACTIVE)).thenReturn(List.of(a));
        return a;
    }

    /** A já entrou há {@code haMinutos}; devolve quanto a B seguinte recebe (0 = não entra). */
    private int seguinte(Integer duraA, int haMinutos, Integer duraB) {
        emAndamento(duraA, haMinutos);
        BotInternalDtos.Claim b = entrega(reuniao(2, 7, 1, duraB));
        return b == null ? 0 : b.maxMinutes();
    }

    @Test
    void duasDeTrintaSeguidasASegundaRecebeSessenta() {
        assertEquals(60, seguinte(30, 29, 30));
    }

    @Test
    void duasDeSessentaSeguidasASegundaEntraComTrintaEDizOMotivoVerdadeiro() {
        emAndamento(60, 59);
        BotSession b = reuniao(2, 7, 1, 60);
        assertEquals(30, entrega(b).maxMinutes());
        assertTrue(b.getStatusTimeline().contains("\"cap\":\"OUTRA\""));
    }

    @Test
    void quemPassouDaDuracaoPrevistaReservaOQueJaGravou() {
        assertEquals(45, seguinte(30, 45, 30)); // 90 menos 45 decorridos
    }

    @Test
    void linkSemFimReservaSessentaMinutos() {
        assertEquals(30, seguinte(null, 5, 60));
    }

    @Test
    void reuniaoDasNoveNaoReservaNadaParaADasQuatorze() {
        // a das 9h já terminou: não está mais no robô e o áudio dela conta no dia
        when(usage.secondsEnqueuedOn(eq(7L), any())).thenReturn(30 * 60L);
        assertEquals(60, entrega(reuniao(2, 7, 1, 60)).maxMinutes());
    }

    @Test
    void quatroMinutosDeSaldoNaoEntraCincoEntra() {
        BotSession s = naVez(300, 0, 86);
        assertTrue(bots.claim().isEmpty());
        assertEquals(BotStatus.LIMITE, s.getStatus());
        assertEquals(BotService.DAY_NOTICE.formatted(90), s.getDetail());

        naVez(300, 0, 85);
        assertEquals(5, bots.claim().orElseThrow().maxMinutes());
        naVez(300, 296, 0);
        assertTrue(bots.claim().isEmpty());
    }

    @Test
    void reuniaoAMeiaNoiteUsaOSaldoDoDiaEmQueComeca() {
        OffsetDateTime meiaNoite = OffsetDateTime.parse("2026-12-08T00:00:00-03:00");
        BotSession s = reuniao(5, 7, 0, 30);
        ReflectionTestUtils.setField(s, "startsAt", meiaNoite);
        ReflectionTestUtils.setField(s, "endsAt", null);
        when(usage.secondsEnqueuedOn(7L, T0)).thenReturn(90 * 60L);   // hoje acabou; amanhã não
        assertEquals(90, entrega(s).maxMinutes());
        verify(usage).secondsEnqueuedOn(7L, meiaNoite);
    }

    @Test
    void acompanhanteComSaldoAssumeQuandoQuemPediuNaoTem() {
        BotSession host = reuniao(1, 7, 1, 30);
        BotSession semSaldo = reuniao(2, 8, 1, 30);
        BotSession comSaldo = reuniao(3, 9, 1, 30);
        semSaldo.setHostSessionId(1L);
        comSaldo.setHostSessionId(1L);
        when(sessions.findByHostSessionId(1L)).thenReturn(List.of(semSaldo, comSaldo));
        when(usage.secondsEnqueuedOn(eq(7L), any())).thenReturn(90 * 60L);
        when(usage.secondsEnqueuedOn(eq(8L), any())).thenReturn(90 * 60L);
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(host), Optional.of(comSaldo));

        BotInternalDtos.Claim claim = bots.claim().orElseThrow();

        assertEquals(3L, claim.sessionId());
        assertEquals(BotStatus.LIMITE, host.getStatus());
        assertNull(comSaldo.getHostSessionId());
        assertEquals(3L, semSaldo.getHostSessionId());
        assertNull(comSaldo.getDetail());
    }

    // ---- quem tirou o robô nunca o recebe de volta (2ª rodada do QA no #507) ----

    /** Anfitrião (7) com um acompanhante que tirou o robô (8) e, se pedido, outro esperando (9). */
    private BotSession[] salaComCancelado(boolean comAgendado) {
        BotSession host = reuniao(1, 7, 1, 30);
        BotSession cancelado = reuniao(2, 8, 1, 30);
        ReflectionTestUtils.setField(cancelado, "status", BotStatus.CANCELADO);
        BotSession esperando = reuniao(3, 9, 1, 30);
        cancelado.setHostSessionId(1L);
        esperando.setHostSessionId(1L);
        when(sessions.findByHostSessionId(1L)).thenReturn(comAgendado ? List.of(cancelado, esperando) : List.of(cancelado));
        return new BotSession[] {host, cancelado, esperando};
    }

    @Test
    void semSaldoDoAnfitriaoQuemCancelouNaoEPromovido() {
        BotSession[] s = salaComCancelado(false);
        when(usage.secondsEnqueuedOn(eq(7L), any())).thenReturn(90 * 60L);
        assertNull(entrega(s[0]));
        assertEquals(BotStatus.CANCELADO, s[1].getStatus());
        assertEquals(1L, s[1].getHostSessionId());
    }

    @Test
    void semSaldoDoAnfitriaoAssumeOAgendadoENaoOCancelado() {
        BotSession[] s = salaComCancelado(true);
        when(usage.secondsEnqueuedOn(eq(7L), any())).thenReturn(90 * 60L);
        when(sessions.lockNextDue(any())).thenReturn(Optional.of(s[0]), Optional.of(s[2]));
        assertEquals(3L, bots.claim().orElseThrow().sessionId());
        assertEquals(BotStatus.CANCELADO, s[1].getStatus());
        assertNull(s[2].getHostSessionId());
    }

    @Test
    void anfitriaoCancelaEQuemCancelouNaoEPromovido() {
        BotSession[] s = salaComCancelado(true);
        when(sessions.findByIdAndOwnerId(1L, 7L)).thenReturn(Optional.of(s[0]));
        bots.cancel(7, 1);
        assertEquals(BotStatus.CANCELADO, s[1].getStatus());
        assertEquals(1L, s[1].getHostSessionId());
        assertNull(s[2].getHostSessionId());
        assertEquals(BotStatus.AGENDADO, s[2].getStatus());
    }

    @Test
    void oStatusDoRoboNaoReviveQuemCancelou() {
        BotSession[] s = salaComCancelado(true);
        entrega(s[0]);
        assertEquals(BotStatus.CANCELADO, s[1].getStatus());
        assertEquals(BotStatus.ENTRANDO, s[2].getStatus());
    }

    @Test
    void peloBotaoAReuniaoQueAtrasaContinuaGravando() {
        CalendarEvent ev = event(42, 7, MeetingPlatform.MEET, MEET, Duration.ofMinutes(-10), true, false); // acaba em 20 min
        when(events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(7L, T0.minusMinutes(15))).thenReturn(List.of(ev));
        bots.join(7, MEET);
        BotSession s = saved();
        ReflectionTestUtils.setField(s, "id", 5L);
        assertEquals(ev.getEndsAt(), s.getEndsAt());                 // vale para a reserva
        assertEquals(90, entrega(s).maxMinutes());                   // 45 min depois do fim são 65: o saldo dá 90
    }
}
