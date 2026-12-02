package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.PublicShareResponse;
import app.ouvira.api.dto.ShareLinkResponse;
import app.ouvira.api.dto.ShareRequest;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.ShareLinkException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.ShareLink;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.ShareLinkRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ShareServiceTest {

    static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");
    static final String TOKEN = "A".repeat(43);

    ShareLinkRepository links = mock(ShareLinkRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    SegmentRepository segments = mock(SegmentRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    ShareService service;

    @BeforeEach
    void setUp() {
        service = new ShareService(links, meetings, speakers, segments, summaries, tasks,
                Clock.fixed(NOW, ZoneOffset.UTC), "https://ouvira.app/");
        when(links.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private Meeting meeting(String status) {
        Meeting m = spy(new Meeting(1L, "Planejamento", "geral", "upload"));
        doReturn(10L).when(m).getId();
        m.setStatus(status);
        m.setDurationS(600);
        return m;
    }

    private void owned(Meeting m) {
        when(meetings.findByIdAndOwnerId(10L, 1L)).thenReturn(Optional.of(m));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC);
    }

    @Test
    void criaLinkComPadroesSemTranscricaoESemValidade() {
        owned(meeting(Meeting.DONE));
        ShareLinkResponse r = service.create(1L, 10L, new ShareRequest(null, null));
        assertFalse(r.includeTranscript());
        assertNull(r.expiresAt());
        assertTrue(r.url().matches("https://ouvira\\.app/c/#[A-Za-z0-9_-]{43}"), r.url());
        verify(links).deleteByMeetingId(10L);
    }

    @Test
    void criaLinkComValidadeETranscricao() {
        owned(meeting(Meeting.DONE));
        ShareLinkResponse r = service.create(1L, 10L, new ShareRequest(true, 7));
        assertTrue(r.includeTranscript());
        assertEquals(now().plusDays(7), r.expiresAt());
    }

    @Test
    void corpoVazioUsaOsPadroes() {
        owned(meeting(Meeting.DONE));
        ShareLinkResponse r = service.create(1L, 10L, null);
        assertFalse(r.includeTranscript());
        assertNull(r.expiresAt());
    }

    @Test
    void validadeForaDe1a30Recusa() {
        owned(meeting(Meeting.DONE));
        assertThrows(BadRequestException.class, () -> service.create(1L, 10L, new ShareRequest(false, 0)));
        assertThrows(BadRequestException.class, () -> service.create(1L, 10L, new ShareRequest(false, 31)));
        verify(links, never()).save(any());
    }

    @Test
    void reuniaoQueNaoEstaProntaDa409() {
        owned(meeting(Meeting.PROCESSING));
        assertThrows(ConflictException.class, () -> service.create(1L, 10L, new ShareRequest(false, 7)));
    }

    @Test
    void reuniaoDeOutraPessoaDa404() {
        when(meetings.findByIdAndOwnerId(10L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.create(2L, 10L, new ShareRequest(false, 7)));
        assertThrows(NotFoundException.class, () -> service.get(2L, 10L));
        assertThrows(NotFoundException.class, () -> service.revoke(2L, 10L));
        verify(links, never()).deleteByMeetingId(any());
    }

    @Test
    void cadaLinkTemTokenNovoAleatorio() {
        owned(meeting(Meeting.DONE));
        service.create(1L, 10L, new ShareRequest(false, null));
        service.create(1L, 10L, new ShareRequest(false, null));
        ArgumentCaptor<ShareLink> saved = ArgumentCaptor.forClass(ShareLink.class);
        verify(links, times(2)).save(saved.capture());
        assertNotEquals(saved.getAllValues().get(0).getToken(), saved.getAllValues().get(1).getToken());
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 1000; i++) tokens.add(service.newToken());
        assertEquals(1000, tokens.size());
        assertTrue(tokens.stream().allMatch(t -> t.matches("[A-Za-z0-9_-]{43}")));
    }

    @Test
    void getDevolveLinkAtivoE404SeExpirado() {
        owned(meeting(Meeting.DONE));
        when(links.findByMeetingId(10L)).thenReturn(Optional.of(new ShareLink(10L, TOKEN, now().plusDays(1), true)));
        assertEquals("https://ouvira.app/c/#" + TOKEN, service.get(1L, 10L).url());

        when(links.findByMeetingId(10L)).thenReturn(Optional.of(new ShareLink(10L, TOKEN, now(), true)));
        assertThrows(NotFoundException.class, () -> service.get(1L, 10L));

        when(links.findByMeetingId(10L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.get(1L, 10L));
    }

    @Test
    void revogaApagaOLink() {
        owned(meeting(Meeting.DONE));
        service.revoke(1L, 10L);
        verify(links).deleteByMeetingId(10L);
    }

    private void publicFixture(boolean includeTranscript, OffsetDateTime expiresAt, String status) {
        when(links.findByToken(TOKEN)).thenReturn(Optional.of(new ShareLink(10L, TOKEN, expiresAt, includeTranscript)));
        Meeting m = meeting(status);
        when(meetings.findById(10L)).thenReturn(Optional.of(m));
        Speaker a = spy(new Speaker(10L, "SPEAKER_00"));
        doReturn(100L).when(a).getId();
        a.setDisplayName("Ana");
        when(speakers.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(a));
        when(segments.findByMeetingIdOrderByStartMsAsc(10L)).thenReturn(List.of(new Segment(10L, 100L, 12_000, 40_000, "Bom dia.")));
        when(summaries.findById(10L)).thenReturn(Optional.of(new Summary(10L, "Resumo.", List.of("Entrega em 26/12"), "m")));
        when(tasks.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(new Task(10L, "Bruno", "Confirmar com o cliente", null, 2_615_000)));
    }

    @Test
    void publicoComTranscricao() {
        publicFixture(true, null, Meeting.DONE);
        PublicShareResponse r = service.open(TOKEN);
        assertEquals("Planejamento", r.title());
        assertEquals(600, r.durationSec());
        assertEquals("Ana", r.speakers().get(0).name());
        assertEquals("#0F766E", r.speakers().get(0).color());
        assertEquals("Resumo.", r.summary());
        assertEquals(List.of("Entrega em 26/12"), r.decisions());
        assertEquals("Confirmar com o cliente", r.tasks().get(0).text());
        assertEquals(2615, r.tasks().get(0).startSec());
        assertTrue(r.includeTranscript());
        assertEquals("SPEAKER_00", r.segments().get(0).speaker());
        assertEquals(12, r.segments().get(0).startSec());
    }

    @Test
    void publicoSemTranscricaoNaoLeSegmentos() {
        publicFixture(false, now().plusDays(3), Meeting.DONE);
        PublicShareResponse r = service.open(TOKEN);
        assertFalse(r.includeTranscript());
        assertNull(r.segments());
        assertEquals(now().plusDays(3), r.expiresAt());
        verify(segments, never()).findByMeetingIdOrderByStartMsAsc(any());
    }

    @Test
    void publicoExpiradoDa410() {
        publicFixture(true, now(), Meeting.DONE);
        ShareLinkException e = assertThrows(ShareLinkException.class, () -> service.open(TOKEN));
        assertEquals(ShareLinkException.EXPIRED, e.getCode());
        assertEquals(410, e.getStatus().value());
    }

    @Test
    void publicoInexistenteOuMalFormadoDa404() {
        when(links.findByToken(any())).thenReturn(Optional.empty());
        for (String t : new String[] {TOKEN, "curto", "A".repeat(44), "../" + "A".repeat(40), null}) {
            ShareLinkException e = assertThrows(ShareLinkException.class, () -> service.open(t));
            assertEquals(ShareLinkException.NOT_FOUND, e.getCode());
            assertEquals(404, e.getStatus().value());
        }
        verify(links, times(1)).findByToken(any());   // só o token bem formado chega ao banco
    }

    @Test
    void publicoDeReuniaoQueNaoEstaProntaDa404() {
        publicFixture(true, null, Meeting.PROCESSING);
        assertEquals(ShareLinkException.NOT_FOUND, assertThrows(ShareLinkException.class, () -> service.open(TOKEN)).getCode());
    }
}
