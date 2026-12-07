package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.CoachReportResponse;
import app.ouvira.api.dto.CoachTrendsResponse;
import app.ouvira.api.dto.CoachWeeklyTrendsResponse;
import app.ouvira.api.dto.MeetingInsightsResponse;
import app.ouvira.api.dto.MeetingSentiment;
import app.ouvira.api.model.Summary;
import java.time.LocalDate;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.CoachReportRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CoachServiceTest {

    MeetingRepository meetings = mock(MeetingRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    SegmentRepository segments = mock(SegmentRepository.class);
    AppUserRepository users = mock(AppUserRepository.class);
    CoachReportRepository cache = mock(CoachReportRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    CoachService service;

    @BeforeEach
    void setUp() {
        service = new CoachService(meetings, speakers, segments, users, cache, new ObjectMapper(),
                new MeetingAccess(meetings), summaries);
        when(cache.find(anyLong())).thenReturn(Optional.empty());
    }

    private Meeting meeting(long id, String status) {
        Meeting m = spy(new Meeting(1L, "Reunião " + id, "geral", "upload"));
        doReturn(id).when(m).getId();
        m.setStatus(status);
        return m;
    }

    private Speaker speaker(long id, long meetingId, String label, String name) {
        Speaker s = spy(new Speaker(meetingId, label));
        doReturn(id).when(s).getId();
        s.setDisplayName(name);
        return s;
    }

    private Segment seg(long speakerId, int start, int end, String text) {
        return new Segment(10L, speakerId, start, end, text);
    }

    private void conversa(long meetingId, String nomeA) {
        Speaker a = speaker(100 + meetingId, meetingId, "SPEAKER_00", nomeA);
        Speaker b = speaker(200 + meetingId, meetingId, "SPEAKER_01", "Bia");
        when(speakers.findByMeetingIdOrderByIdAsc(meetingId)).thenReturn(List.of(a, b));
        when(segments.findByMeetingIdOrderByStartMsAsc(meetingId)).thenReturn(List.of(
                seg(100 + meetingId, 0, 30_000, "Então, tipo, né, a gente precisa fechar isso hoje."),
                seg(200 + meetingId, 30_100, 40_000, "Combinado.")));
    }

    @Test
    void relatorioComNomesCoresECache() {
        Meeting m = meeting(10, Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        conversa(10, null);

        CoachReportResponse r = service.report(1L, 10L);

        assertEquals(2, r.speakers().size());
        assertEquals("Falante 1", r.speakers().get(0).name());
        assertEquals("#0F766E", r.speakers().get(0).color());
        assertEquals(3, r.speakers().get(0).fillerTotal());
        assertEquals(1, r.speakers().get(1).interruptionsMade());   // 0,1 s depois: conta como interrupção
        assertEquals(75.2, r.speakers().get(0).talkPercent(), 0.2);
        verify(cache).save(eq(10L), eq(SpeechCoach.VERSION), anyString());
    }

    @Test
    void usaOCacheQuandoAVersaoBate() throws Exception {
        Meeting m = meeting(10, Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        conversa(10, "Ana");
        String json = new ObjectMapper().writeValueAsString(SpeechCoach.analyze(List.of(
                new SpeechCoach.Turn("SPEAKER_00", 0, 60_000, "oi oi oi"))));
        when(cache.find(10L)).thenReturn(Optional.of(new CoachReportRepository.Cached(SpeechCoach.VERSION, json)));

        CoachReportResponse r = service.report(1L, 10L);

        assertEquals(1, r.speakers().size());
        assertEquals("Ana", r.speakers().get(0).name());
        verifyNoInteractions(segments);
        verify(cache, never()).save(anyLong(), anyInt(), anyString());
    }

    @Test
    void cacheDeVersaoAntigaERecalculado() {
        Meeting m = meeting(10, Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        conversa(10, "Ana");
        when(cache.find(10L)).thenReturn(Optional.of(new CoachReportRepository.Cached(0, "[]")));
        assertEquals(2, service.report(1L, 10L).speakers().size());
        verify(cache).save(eq(10L), eq(SpeechCoach.VERSION), anyString());
    }

    @Test
    void reuniaoDeOutraPessoaERetorna404EAindaNaoProcessadaRetorna409() {
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.report(2L, 10L));
        Meeting processing = meeting(11, Meeting.PROCESSING);
        when(meetings.findByIdAndOwnerId(11L, 1L)).thenReturn(Optional.of(processing));
        assertThrows(ConflictException.class, () -> service.report(1L, 11L));
    }

    @Test
    void tendenciasIdentificamOFalantePeloNome() {
        AppUser ana = new AppUser("ana@x.com");
        ana.setName("Ana Souza");
        when(users.findById(1L)).thenReturn(Optional.of(ana));
        List<Meeting> recent = List.of(meeting(10, Meeting.DONE), meeting(11, Meeting.DONE));
        when(meetings.findTop10ByOwnerIdAndStatusOrderByCreatedAtDescIdDesc(1L, Meeting.DONE)).thenReturn(recent);
        conversa(10, "Ana");      // primeiro nome: identificada
        conversa(11, null);       // sem nome: não identificada nesta

        CoachTrendsResponse t = service.trends(1L);

        assertEquals("voce", t.basis());
        assertEquals(2, t.meetingsConsidered());
        assertEquals(1, t.meetingsIdentified());
        assertTrue(t.meetings().get(0).identified());
        assertFalse(t.meetings().get(1).identified());
        assertFalse(t.topFillers().isEmpty());
        assertTrue(t.note().contains("1 de 2"));
    }

    @Test
    void semIdentificarDevolveMediaGeralComExplicacao() {
        AppUser ana = new AppUser("ana@x.com");
        when(users.findById(1L)).thenReturn(Optional.of(ana));
        List<Meeting> recent = List.of(meeting(10, Meeting.DONE));
        when(meetings.findTop10ByOwnerIdAndStatusOrderByCreatedAtDescIdDesc(1L, Meeting.DONE)).thenReturn(recent);
        conversa(10, null);

        CoachTrendsResponse t = service.trends(1L);

        assertEquals("geral", t.basis());
        assertEquals(0, t.meetingsIdentified());
        assertTrue(t.note().contains("Não encontramos um falante com o seu nome"));
        assertTrue(t.averages().wordsPerMinute() > 0);
    }

    @Test
    void semReunioesNaoQuebra() {
        when(users.findById(1L)).thenReturn(Optional.of(new AppUser("ana@x.com")));
        when(meetings.findTop10ByOwnerIdAndStatusOrderByCreatedAtDescIdDesc(1L, Meeting.DONE)).thenReturn(List.of());
        CoachTrendsResponse t = service.trends(1L);
        assertEquals(0, t.meetingsConsidered());
        assertEquals(0.0, t.averages().wordsPerMinute());
    }

    @Test
    void reconheceONomeDoUsuario() {
        AppUser u = new AppUser("joao.silva@x.com");
        u.setName("João Pedro Silva");
        assertTrue(CoachService.isMe(u, speaker(1, 1, "S0", "joão")));
        assertTrue(CoachService.isMe(u, speaker(1, 1, "S0", "Joao Pedro Silva")));
        assertTrue(CoachService.isMe(u, speaker(1, 1, "S0", "Eu")));
        assertFalse(CoachService.isMe(u, speaker(1, 1, "S0", "João Carlos")));
        assertFalse(CoachService.isMe(u, speaker(1, 1, "S0", null)));
        assertFalse(CoachService.isMe(u, speaker(1, 1, "S0", "Bia")));
    }

    // ---- sentimento e engajamento: quem vê o quê ----

    private void reuniaoComSentimento(long id) {
        conversa(id, "Ana");
        Summary summary = new Summary(id, "Resumo", List.of(), "m");
        summary.setSentiment(new MeetingSentiment(new MeetingSentiment.Mood("positivo", 0.6, "Clima bom"),
                List.of(new MeetingSentiment.SpeakerMood(1, "positivo", 0.7, "Animada"),
                        new MeetingSentiment.SpeakerMood(2, "negativo", -0.5, "Cansada")),
                List.of(new MeetingSentiment.TopicMood("Prazo", "neutro", 0.0))));
        when(summaries.findById(id)).thenReturn(Optional.of(summary));
    }

    @Test
    void donaVeSentimentoEEngajamentoDeTodosOsFalantes() {
        Meeting m = meeting(10, Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        AppUser dona = new AppUser("dona@x.com");
        when(users.findById(1L)).thenReturn(Optional.of(dona));
        reuniaoComSentimento(10);

        MeetingInsightsResponse r = service.insights(1L, 10L);

        assertTrue(r.detailed());
        assertEquals(2, r.speakers().size());
        assertEquals(0.7, r.speakers().get(0).sentiment().score(), 0.001);
        assertEquals("negativo", r.speakers().get(1).sentiment().label());
        assertNotNull(r.speakers().get(1).engagement());
        assertEquals("positivo", r.tone().label());
        assertEquals(1, r.topics().size());
        assertTrue(r.engagement().score() >= 0 && r.engagement().score() <= 100);
    }

    @Test
    void membroDeEquipeVeSoOAgregadoENaoOsColegas() {
        Meeting m = meeting(10, Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(10L, 2L)).thenReturn(Optional.of(m));
        AppUser membro = new AppUser("carlos@x.com");
        membro.setName("Carlos Dias");
        when(users.findById(2L)).thenReturn(Optional.of(membro));
        reuniaoComSentimento(10);   // falantes: Ana e Bia

        MeetingInsightsResponse r = service.insights(2L, 10L);

        assertFalse(r.detailed());
        assertTrue(r.speakers().isEmpty());
        assertNotNull(r.tone());
        assertNotNull(r.engagement());
    }

    @Test
    void membroDeEquipeVeASiMesmoQuandoHaUmFalanteComOSeuNome() {
        Meeting m = meeting(10, Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(10L, 2L)).thenReturn(Optional.of(m));
        AppUser ana = new AppUser("ana@x.com");
        ana.setName("Ana Souza");
        when(users.findById(2L)).thenReturn(Optional.of(ana));
        reuniaoComSentimento(10);

        MeetingInsightsResponse r = service.insights(2L, 10L);

        assertFalse(r.detailed());
        assertEquals(1, r.speakers().size());
        assertEquals("Ana", r.speakers().get(0).name());
    }

    @Test
    void forasteiroRecebe404EReuniaoNaoProcessadaRecebe409() {
        when(meetings.findByIdAndOwnerId(10L, 3L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(10L, 3L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.insights(3L, 10L));
        Meeting processing = meeting(11, Meeting.PROCESSING);
        when(meetings.findByIdAndOwnerId(11L, 1L)).thenReturn(Optional.of(processing));
        assertThrows(ConflictException.class, () -> service.insights(1L, 11L));
    }

    @Test
    void reuniaoAntigaSemSentimentoContinuaFuncionando() {
        Meeting m = meeting(10, Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        when(users.findById(1L)).thenReturn(Optional.of(new AppUser("dona@x.com")));
        conversa(10, "Ana");
        when(summaries.findById(10L)).thenReturn(Optional.empty());

        MeetingInsightsResponse r = service.insights(1L, 10L);

        assertNull(r.tone());
        assertTrue(r.topics().isEmpty());
        assertEquals(2, r.speakers().size());
        assertNull(r.speakers().get(0).sentiment());
    }

    // ---- Coaching Trends semanal ----

    @Test
    void serieSemanalCompletaSemanasSemReuniao() {
        LocalDate segunda = LocalDate.of(2026, 11, 30);
        LocalDate primeira = CoachService.firstWeek(LocalDate.of(2026, 12, 3), 3);   // quinta
        assertEquals(LocalDate.of(2026, 11, 16), primeira);
        var linhas = List.of(
                new CoachReportRepository.WeekRow(LocalDate.of(2026, 11, 16), 2, 1, 130.0, 3.0, 40.0, 1.0, 62.0, 0.3),
                new CoachReportRepository.WeekRow(segunda, 1, 1, 120.0, 2.0, 30.0, 0.0, 70.0, null));

        CoachWeeklyTrendsResponse r = CoachService.buildWeekly(3, primeira, linhas);

        assertEquals(3, r.series().size());
        assertEquals(2, r.series().get(0).meetings());
        assertEquals(0, r.series().get(1).meetings());          // semana de 23/11 sem reunião
        assertNull(r.series().get(1).engagement());
        assertEquals(segunda, r.series().get(2).weekStart());
        assertNull(r.series().get(2).sentiment());
        assertTrue(r.note().contains("2 de 3"));
    }

    @Test
    void semReunioesAvisaNaNota() {
        CoachWeeklyTrendsResponse r = CoachService.buildWeekly(4, LocalDate.of(2026, 11, 9), List.of());
        assertEquals(4, r.series().size());
        assertTrue(r.note().contains("Ainda não há"));
    }

    @Test
    void trendsSemanalLimitaAsSemanasEUsaOsNomesDoUsuario() {
        AppUser u = new AppUser("joao.silva@x.com");
        u.setName("João Silva");
        when(users.findById(1L)).thenReturn(Optional.of(u));
        when(meetings.findByOwnerIdAndStatusAndCreatedAtGreaterThanEqual(anyLong(), anyString(), any())).thenReturn(List.of());
        when(cache.weekly(anyLong(), any(), anyInt(), any(), any())).thenReturn(List.of());

        CoachWeeklyTrendsResponse r = service.weeklyTrends(1L, 999);

        assertEquals(CoachService.MAX_WEEKS, r.weeks());
        org.mockito.ArgumentCaptor<List<String>> exact = org.mockito.ArgumentCaptor.forClass(List.class);
        org.mockito.ArgumentCaptor<List<String>> first = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(cache).weekly(eq(1L), any(), eq(SpeechCoach.VERSION), exact.capture(), first.capture());
        assertTrue(exact.getValue().contains("joao silva"));
        assertTrue(exact.getValue().contains("joão silva"));
        assertTrue(first.getValue().contains("joao"));
    }
}
