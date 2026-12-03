package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.provider.Embedder;
import app.ouvira.api.provider.FakeEmbedder;
import app.ouvira.api.repository.ChunkRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChunkIndexerTest {

    @Test
    void juntaTrechosCurtosEPartePalavrasLongasMantendoTempoEFalantes() {
        List<Segment> segs = List.of(
                new Segment(1L, 7L, 0, 5_000, "Bom dia."),
                new Segment(1L, 8L, 5_000, 9_000, "Vamos começar."),
                new Segment(1L, 7L, 9_000, 20_000, "palavra ".repeat(100).strip()));

        List<ChunkIndexer.Draft> drafts = ChunkIndexer.group(segs);

        assertTrue(drafts.size() >= 2);
        assertEquals(0, drafts.get(0).startMs);
        assertTrue(drafts.get(0).text.toString().startsWith("Bom dia. Vamos começar."));
        assertEquals(java.util.Set.of(7L, 8L), drafts.get(0).speakerIds);
        drafts.forEach(d -> assertTrue(d.text.length() <= ChunkIndexer.MAX_CHARS));
    }

    @Test
    void ignoraTrechoVazio() {
        assertTrue(ChunkIndexer.group(List.of(new Segment(1L, null, 0, 1, "  "))).isEmpty());
    }

    @Test
    void gravaOsTrechosNoDonoDaReuniao() {
        SegmentRepository segments = mock(SegmentRepository.class);
        MeetingRepository meetings = mock(MeetingRepository.class);
        ChunkRepository chunks = mock(ChunkRepository.class);
        Meeting m = new Meeting(42L, "Daily", "daily", "upload");
        when(meetings.findById(5L)).thenReturn(Optional.of(m));
        when(segments.findByMeetingIdOrderByStartMsAsc(5L)).thenReturn(List.of(new Segment(5L, 1L, 0, 3000, "Olá, pessoal.")));
        Embedder embedder = new FakeEmbedder();

        new ChunkIndexer(segments, meetings, chunks, embedder).index(5L);

        ArgumentCaptor<List<ChunkRepository.NewChunk>> rows = ArgumentCaptor.captor();
        verify(chunks).replaceMeeting(eq(42L), eq(5L), eq("fake"), rows.capture());
        assertEquals(1, rows.getValue().size());
        assertEquals(Embedder.DIMENSIONS, rows.getValue().get(0).embedding().length);
    }
}
