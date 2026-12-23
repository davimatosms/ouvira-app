package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.MeetingDetailResponse;
import app.ouvira.api.dto.MeetingSummaryResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.dto.UpdateMeetingRequest;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingErrorCode;
import app.ouvira.api.dto.MeetingStatusEvent;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.AskHistoryRepository;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MeetingServiceTest {

    MeetingRepository meetings = mock(MeetingRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    SegmentRepository segments = mock(SegmentRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    JobQueueRepository jobs = mock(JobQueueRepository.class);
    AudioStorage storage = mock(AudioStorage.class);
    QueueService queue = mock(QueueService.class);
    PlanService plans = mock(PlanService.class);
    AskHistoryRepository askHistory = mock(AskHistoryRepository.class);
    app.ouvira.api.repository.BotSessionRepository botSessions = mock(app.ouvira.api.repository.BotSessionRepository.class);
    app.ouvira.api.repository.BotSettingsRepository botSettings = mock(app.ouvira.api.repository.BotSettingsRepository.class);
    MeetingService service;

    @BeforeEach
    void setUp() {
        service = new MeetingService(meetings, speakers, segments, summaries, tasks, jobs, storage, queue, plans, askHistory, botSessions, botSettings);
    }

    private Meeting meeting(String status) {
        Meeting m = spy(new Meeting(1L, "Daily", "daily", "upload"));
        doReturn(10L).when(m).getId();
        m.setStatus(status);
        return m;
    }

    @Test
    void filtraPorDonoEAgrupaFalantesComCores() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.search(1L, "%dai%", "DONE")).thenReturn(List.of(m));
        Speaker a = spy(new Speaker(10L, "SPEAKER_00"));
        Speaker b = spy(new Speaker(10L, "SPEAKER_01"));
        b.setDisplayName("Bia");
        when(speakers.findByMeetingIdInOrderByIdAsc(List.of(10L))).thenReturn(List.of(a, b));

        List<MeetingSummaryResponse> r = service.list(1L, " dai ", "done");

        assertEquals(1, r.size());
        assertEquals("Falante 1", r.get(0).speakers().get(0).name());
        assertEquals("#0F766E", r.get(0).speakers().get(0).color());
        assertEquals("Bia", r.get(0).speakers().get(1).name());
        assertEquals("#86198F", r.get(0).speakers().get(1).color());
    }

    private Meeting reuniao(long id) {
        Meeting m = spy(new Meeting(1L, "R" + id, "geral", "upload"));
        doReturn(id).when(m).getId();
        return m;
    }

    @Test
    void paginaComMaisReunioesDevolveOCursorDaUltima() {
        Meeting a = reuniao(3), b = reuniao(2), c = reuniao(1);
        when(meetings.searchPage(eq(1L), eq("%%"), eq(""), any(), eq(Long.MAX_VALUE), eq(org.springframework.data.domain.PageRequest.of(0, 3))))
                .thenReturn(List.of(a, b, c));

        var page = service.page(1L, null, null, 2, null);

        assertEquals(2, page.items().size());
        assertEquals(b.getPublicId(), page.nextCursor());
    }

    @Test
    void ultimaPaginaNaoTemCursor() {
        Meeting unica = reuniao(1);
        when(meetings.searchPage(eq(1L), any(), any(), any(), any(), any())).thenReturn(List.of(unica));
        assertNull(service.page(1L, null, null, null, null).nextCursor());
        verify(meetings).searchPage(eq(1L), any(), any(), any(), any(), eq(org.springframework.data.domain.PageRequest.of(0, 51)));
    }

    @Test
    void cursorContinuaDepoisDaReuniaoIndicada() {
        Meeting cursor = reuniao(7);
        doReturn(java.time.OffsetDateTime.parse("2026-12-01T10:00:00Z")).when(cursor).getCreatedAt();
        when(meetings.findByPublicIdAndOwnerId(cursor.getPublicId(), 1L)).thenReturn(java.util.Optional.of(cursor));
        when(meetings.searchPage(any(), any(), any(), any(), any(), any())).thenReturn(List.of());

        service.page(1L, null, null, 10, cursor.getPublicId().toString());

        verify(meetings).searchPage(eq(1L), eq("%%"), eq(""), eq(java.time.OffsetDateTime.parse("2026-12-01T10:00:00Z")), eq(7L), any());
    }

    @Test
    void limiteForaDaFaixaECursorInvalidoDao400() {
        var e = assertThrows(app.ouvira.api.exception.BadRequestException.class, () -> service.page(1L, null, null, 0, null));
        assertEquals("O limite precisa estar entre 1 e 100.", e.getMessage());
        assertThrows(app.ouvira.api.exception.BadRequestException.class, () -> service.page(1L, null, null, 101, null));
        assertThrows(app.ouvira.api.exception.BadRequestException.class, () -> service.page(1L, null, null, null, "abc"));
        // reunião de outra pessoa (ou que não existe) não serve de cursor
        assertThrows(app.ouvira.api.exception.BadRequestException.class,
                () -> service.page(1L, null, null, null, java.util.UUID.randomUUID().toString()));
    }

    @Test
    void listaVaziaNaoConsultaFalantes() {
        when(meetings.search(1L, "%%", "")).thenReturn(List.of());
        assertTrue(service.list(1L, null, null).isEmpty());
        verifyNoInteractions(speakers);
    }

    @Test
    void reuniaoDeOutroDonoDa404() {
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.get(2L, 10L));
        assertThrows(NotFoundException.class, () -> service.delete(2L, 10L));
        assertThrows(NotFoundException.class, () -> service.reprocess(2L, 10L));
    }

    @Test
    void patchAlteraTituloENomeDeFalante() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        Speaker s = new Speaker(10L, "SPEAKER_00");
        when(speakers.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(s));

        MeetingDetailResponse r = service.update(1L, 10L, new UpdateMeetingRequest("Novo título", null,
                List.of(new UpdateMeetingRequest.SpeakerRename("SPEAKER_00", " Ana "))));

        assertEquals("Novo título", m.getTitle());
        assertEquals("Ana", s.getDisplayName());
        assertEquals("Novo título", r.title());
    }

    @Test
    void apagarONomeVoltaAoFalanteNSemRepetirNumero() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        Speaker a = new Speaker(10L, "SPEAKER_00");
        Speaker b = new Speaker(10L, "SPEAKER_01");
        a.setDisplayName("Falante 2");   // gravado pela tela antiga (#508)
        b.setDisplayName("Ana");
        when(speakers.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(a, b));

        MeetingDetailResponse r = service.update(1L, 10L, new UpdateMeetingRequest(null, null,
                List.of(new UpdateMeetingRequest.SpeakerRename("SPEAKER_01", "SPEAKER_01"))));

        assertNull(b.getDisplayName());
        assertEquals(List.of("Falante 1", "Falante 2"), r.speakers().stream().map(s -> s.name()).toList());
        verify(speakers, org.mockito.Mockito.never()).delete(any());
    }

    @Test
    void doisFalantesComOMesmoNomeViramUmSo() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        Speaker a = new Speaker(10L, "SPEAKER_00");
        Speaker b = new Speaker(10L, "SPEAKER_01");
        Speaker c = new Speaker(10L, "SPEAKER_02");
        org.springframework.test.util.ReflectionTestUtils.setField(a, "id", 1L);
        org.springframework.test.util.ReflectionTestUtils.setField(b, "id", 2L);
        org.springframework.test.util.ReflectionTestUtils.setField(c, "id", 3L);
        a.setDisplayName("Davi");
        c.setDisplayName("Bia");
        when(speakers.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(a, b, c));

        service.update(1L, 10L, new UpdateMeetingRequest(null, null,
                List.of(new UpdateMeetingRequest.SpeakerRename("SPEAKER_01", " davi "))));

        verify(segments).moveSpeaker(10L, 2L, 1L);
        verify(speakers).delete(b);
        verify(speakers, org.mockito.Mockito.never()).delete(a);
        verify(speakers, org.mockito.Mockito.never()).delete(c);
    }

    /** Falantes com os nomes dados (null = sem nome), tarefas com os responsáveis dados, e um PATCH de nome (#519). */
    private List<String> donosDepoisDeRenomear(List<String> nomes, String rotulo, String novo, String... donos) {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        List<Speaker> falantes = new java.util.ArrayList<>();
        for (int i = 0; i < nomes.size(); i++) {
            Speaker s = spy(new Speaker(10L, "SPEAKER_0" + i));
            doReturn((long) i + 1).when(s).getId();
            s.setDisplayName(nomes.get(i));
            falantes.add(s);
        }
        when(speakers.findByMeetingIdOrderByIdAsc(10L)).thenReturn(falantes);
        List<app.ouvira.api.model.Task> tarefas = java.util.Arrays.stream(donos)
                .map(d -> new app.ouvira.api.model.Task(10L, d, "Fazer", null, null)).toList();
        when(tasks.findByMeetingIdOrderByIdAsc(10L)).thenReturn(tarefas);

        service.update(1L, 10L, new UpdateMeetingRequest(null, null,
                List.of(new UpdateMeetingRequest.SpeakerRename(rotulo, novo))));

        return tarefas.stream().map(app.ouvira.api.model.Task::getAssignee).toList();
    }

    @Test
    void renomearFalanteRenomeiaOResponsavelDasTarefas() {
        assertEquals(java.util.Arrays.asList("Ana", "Ana", "Falante 1", "Carlos", null),
                donosDepoisDeRenomear(java.util.Arrays.asList(null, null), "SPEAKER_01", "Ana",
                        "Falante 2", "SPEAKER_01", "Falante 1", "Carlos", null));
    }

    @Test
    void trocarONomeLevaATarefaDoNomeAnterior() {
        assertEquals(List.of("Bia", "Carlos"),
                donosDepoisDeRenomear(List.of("Ana"), "SPEAKER_00", "Bia", "Ana", "Carlos"));
    }

    @Test
    void juntarFalantesRenumeraOsResponsaveisSemTrocaEmCadeia() {
        assertEquals(List.of("Ana", "Ana", "Falante 2", "Falante 3"),
                donosDepoisDeRenomear(java.util.Arrays.asList("Ana", null, null, null), "SPEAKER_01", "ana",
                        "Ana", "Falante 2", "Falante 3", "Falante 4"));
    }

    @Test
    void apagarONomeDevolveATarefaAoFalanteN() {
        assertEquals(List.of("Falante 2", "Carlos"),
                donosDepoisDeRenomear(java.util.Arrays.asList(null, "Ana"), "SPEAKER_01", "", "Ana", "Carlos"));
    }

    @Test
    void falantesSemNomeNaoSeJuntam() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        when(speakers.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(new Speaker(10L, "SPEAKER_00"), new Speaker(10L, "SPEAKER_01")));

        service.update(1L, 10L, new UpdateMeetingRequest(null, null, List.of()));

        verify(segments, org.mockito.Mockito.never()).moveSpeaker(any(), any(), any());
        verify(speakers, org.mockito.Mockito.never()).delete(any());
    }

    @Test
    void deleteApagaAudiosPendentes() {
        Meeting m = meeting(Meeting.FAILED);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        when(jobs.findByMeetingId(10L)).thenReturn(List.of(new Job(10L, "x.mp3")));

        service.delete(1L, 10L);

        verify(storage).delete("x.mp3");
        verify(meetings).delete(m);
    }

    @Test
    void deleteDaReuniaoApagaAsPerguntasQueCitamEla() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));

        service.delete(1L, 10L);

        verify(askHistory).deleteCitingMeeting(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void reprocessSoSeFailed() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        assertThrows(ConflictException.class, () -> service.reprocess(1L, 10L));
    }

    @Test
    void reprocessExigeOAudio() {
        Meeting m = meeting(Meeting.FAILED);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        when(jobs.findFirstByMeetingIdOrderByIdDesc(10L)).thenReturn(Optional.of(new Job(10L, null)));
        assertThrows(ConflictException.class, () -> service.reprocess(1L, 10L));
    }

    @Test
    void reprocessReenfileira() {
        Meeting m = meeting(Meeting.FAILED);
        Job job = new Job(10L, "x.mp3");
        job.setStatus(Job.FAILED);
        job.setAttempts(3);
        m.setErrorCode(MeetingErrorCode.TRANSCRIPTION_FAILED);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        when(jobs.findFirstByMeetingIdOrderByIdDesc(10L)).thenReturn(Optional.of(job));
        when(storage.exists("x.mp3")).thenReturn(true);
        when(queue.info(any(), any())).thenReturn(new QueueResponse(new java.util.UUID(0, 10L), "QUEUED", 1, "em alguns minutos"));

        QueueResponse r = service.reprocess(1L, 10L);

        assertEquals("QUEUED", r.status());
        assertEquals(Job.QUEUED, job.getStatus());
        assertEquals(0, job.getAttempts());
        assertEquals(Meeting.QUEUED, m.getStatus());
        assertNull(m.getErrorCode());
    }

    @Test
    void falhaExpoeErrorCodeNoDetalheENoStatus() {
        Meeting m = meeting(Meeting.FAILED);
        m.setErrorCode(MeetingErrorCode.SUMMARY_FAILED);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));

        assertEquals(MeetingErrorCode.SUMMARY_FAILED, service.get(1L, 10L).errorCode());
        assertEquals(MeetingErrorCode.SUMMARY_FAILED, service.status(1L, 10L).errorCode());
    }

    @Test
    void falhaAntigaSemCodigoViraInternal() {
        Meeting m = meeting(Meeting.FAILED);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));

        assertEquals(MeetingErrorCode.INTERNAL, service.status(1L, 10L).errorCode());
    }

    @Test
    void semFalhaErrorCodeENulo() {
        Meeting m = meeting(Meeting.DONE);
        m.setErrorCode(MeetingErrorCode.INTERNAL); // resto antigo não vaza
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));

        assertNull(service.get(1L, 10L).errorCode());
        MeetingStatusEvent e = service.status(1L, 10L);
        assertNull(e.errorCode());
    }

    @Test
    void detalheMostraAudioDisponivelSoDentroDoPrazo() {
        Meeting m = meeting(Meeting.DONE);
        m.attachAudio("a.ogg", 10, "audio/ogg", java.time.OffsetDateTime.now().plusDays(10));
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        MeetingDetailResponse r = service.get(1L, 10L);
        assertTrue(r.audioAvailable());
        assertNotNull(r.audioExpiresAt());

        m.clearAudio();
        r = service.get(1L, 10L);
        assertFalse(r.audioAvailable());
        assertNull(r.audioExpiresAt());
    }

    @Test
    void detalheParaMembroDeEquipeNaoEDaDonaENaoMostraAudio() {
        Meeting m = meeting(Meeting.DONE);
        m.attachAudio("a.ogg", 10, "audio/ogg", java.time.OffsetDateTime.now().plusDays(10));
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(10L, 2L)).thenReturn(Optional.of(m));
        MeetingDetailResponse r = service.get(2L, 10L);
        assertFalse(r.mine());
        assertFalse(r.audioAvailable());
        assertNull(r.audioExpiresAt());

        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        assertTrue(service.get(1L, 10L).mine());
    }

    private app.ouvira.api.model.BotSession sessao(String participantsJson) {
        app.ouvira.api.model.BotSession s = mock(app.ouvira.api.model.BotSession.class);
        when(s.getParticipantsJson()).thenReturn(participantsJson);
        return s;
    }

    @Test
    void detalheSugereOsNomesDaChamadaSoParaADonaSemRepetirESemORobo() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        List<app.ouvira.api.model.BotSession> sessoes = List.of(
                sessao("[\"Ana Lima\", \"  Bruno  Costa \", \"Ouvira Notetaker\"]"),
                sessao("[\"ana lima\", \"Carla\"]"),
                sessao("não é json"),
                sessao(null));
        when(botSessions.findByMeetingId(10L)).thenReturn(sessoes);
        assertEquals(List.of("Ana Lima", "Bruno Costa", "Carla"), service.get(1L, 10L).participants());

        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(10L, 2L)).thenReturn(Optional.of(m));
        assertEquals(List.of(), service.get(2L, 10L).participants());
    }

    @Test
    void detalheTiraORoboComONomeQueADonaDeuAEle() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        app.ouvira.api.model.BotSettings cfg = new app.ouvira.api.model.BotSettings(1L);
        cfg.update(null, "  Anotador  da Ana ");
        when(botSettings.findById(1L)).thenReturn(Optional.of(cfg));
        List<app.ouvira.api.model.BotSession> sessoes = List.of(sessao("[\"Ana Lima\", \"anotador da ana\", \"Ouvira Notetaker\"]"));
        when(botSessions.findByMeetingId(10L)).thenReturn(sessoes);
        assertEquals(List.of("Ana Lima"), service.get(1L, 10L).participants());
    }

    @Test
    void detalheSemRoboNaoTemNomesDaChamada() {
        Meeting m = meeting(Meeting.DONE);
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        when(botSessions.findByMeetingId(10L)).thenReturn(List.of());
        assertEquals(List.of(), service.get(1L, 10L).participants());
    }

    @Test
    void deleteDaReuniaoApagaOAudioGuardado() {
        Meeting m = meeting(Meeting.DONE);
        m.attachAudio("a.ogg", 10, "audio/ogg", java.time.OffsetDateTime.now().plusDays(10));
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
        service.delete(1L, 10L);
        verify(storage).delete("a.ogg");
    }
}
