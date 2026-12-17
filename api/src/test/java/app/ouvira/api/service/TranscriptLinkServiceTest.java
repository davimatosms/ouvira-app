package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.PublicTranscriptResponse;
import app.ouvira.api.exception.ShareLinkException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.TranscriptLink;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.TranscriptLinkRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TranscriptLinkServiceTest {

    static final String TOKEN = "B".repeat(43);

    TranscriptLinkRepository links = mock(TranscriptLinkRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    SegmentRepository segments = mock(SegmentRepository.class);
    TranscriptLinkService service;

    @BeforeEach
    void setUp() {
        service = new TranscriptLinkService(links, meetings, speakers, segments, "https://ouvira.app/");
        when(links.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private void meeting(String status) {
        Meeting m = spy(new Meeting(1L, "Planejamento", "geral", "upload"));
        doReturn(10L).when(m).getId();
        m.setStatus(status);
        m.setDurationS(600);
        when(meetings.findById(10L)).thenReturn(Optional.of(m));
    }

    @Test
    void criaLinkNaPrimeiraVezComTokenNoFragmento() {
        when(links.findByMeetingId(10L)).thenReturn(Optional.empty());
        String url = service.urlFor(10L);
        assertTrue(url.matches("https://ouvira\\.app/t/#[A-Za-z0-9_-]{43}"), url);
        verify(links).save(any(TranscriptLink.class));
    }

    @Test
    void reaproveitaOLinkQueJaExiste() {
        when(links.findByMeetingId(10L)).thenReturn(Optional.of(new TranscriptLink(10L, TOKEN)));
        assertEquals("https://ouvira.app/t/#" + TOKEN, service.urlFor(10L));
        verify(links, never()).save(any());
    }

    @Test
    void publicoMostraSoFalantesETranscricao() {
        when(links.findByToken(TOKEN)).thenReturn(Optional.of(new TranscriptLink(10L, TOKEN)));
        meeting(Meeting.DONE);
        Speaker a = spy(new Speaker(10L, "SPEAKER_00"));
        doReturn(100L).when(a).getId();
        a.setDisplayName("Ana");
        when(speakers.findByMeetingIdOrderByIdAsc(10L)).thenReturn(List.of(a));
        when(segments.findByMeetingIdOrderByStartMsAsc(10L)).thenReturn(List.of(new Segment(10L, 100L, 12_000, 40_000, "Bom dia.")));

        PublicTranscriptResponse r = service.open(TOKEN);
        assertEquals("Planejamento", r.title());
        assertEquals(600, r.durationSec());
        assertEquals("Ana", r.speakers().get(0).name());
        assertEquals("SPEAKER_00", r.segments().get(0).speaker());
        assertEquals(12, r.segments().get(0).startSec());
        assertEquals("Bom dia.", r.segments().get(0).text());
    }

    @Test
    void reuniaoAindaProcessandoDa404() {
        when(links.findByToken(TOKEN)).thenReturn(Optional.of(new TranscriptLink(10L, TOKEN)));
        meeting("PROCESSING");
        ShareLinkException e = assertThrows(ShareLinkException.class, () -> service.open(TOKEN));
        assertEquals(ShareLinkException.NOT_FOUND, e.getCode());
    }

    @Test
    void tokenMalformadoOuDesconhecidoDa404() {
        assertEquals(ShareLinkException.NOT_FOUND, assertThrows(ShareLinkException.class, () -> service.open("curto")).getCode());
        when(links.findByToken(TOKEN)).thenReturn(Optional.empty());
        assertEquals(ShareLinkException.NOT_FOUND, assertThrows(ShareLinkException.class, () -> service.open(TOKEN)).getCode());
        verifyNoInteractions(meetings);
    }
}
