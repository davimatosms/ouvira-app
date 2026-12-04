package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.SpeakerStatResponse;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SpeakerStatsTest {

    static Speaker speaker(long id, String label) {
        Speaker s = new Speaker(1L, label);
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    static Segment seg(long speakerId, int startSec, int endSec) {
        return new Segment(1L, speakerId, startSec * 1000, endSec * 1000, "x");
    }

    @Test
    void somaSegundosPorcentagemETurnos() {
        List<Speaker> speakers = List.of(speaker(1, "SPEAKER_00"), speaker(2, "SPEAKER_01"));
        List<Segment> segments = List.of(seg(1, 0, 30), seg(2, 30, 48), seg(1, 48, 70), seg(2, 70, 90));

        List<SpeakerStatResponse> stats = SpeakerStats.compute(speakers, segments);

        assertEquals(new SpeakerStatResponse("SPEAKER_00", 52, 57.8, 2), stats.get(0));
        assertEquals(new SpeakerStatResponse("SPEAKER_01", 38, 42.2, 2), stats.get(1));
    }

    @Test
    void trechosSeguidosDoMesmoFalanteContamUmTurnoSo() {
        List<Speaker> speakers = List.of(speaker(1, "SPEAKER_00"));
        List<SpeakerStatResponse> stats = SpeakerStats.compute(speakers, List.of(seg(1, 0, 10), seg(1, 10, 20)));
        assertEquals(1, stats.get(0).turns());
        assertEquals(20, stats.get(0).seconds());
        assertEquals(100.0, stats.get(0).percent());
    }

    @Test
    void semTrechosTudoZero() {
        List<SpeakerStatResponse> stats = SpeakerStats.compute(List.of(speaker(1, "SPEAKER_00")), List.of());
        assertEquals(new SpeakerStatResponse("SPEAKER_00", 0, 0.0, 0), stats.get(0));
        assertTrue(SpeakerStats.compute(List.of(), List.of()).isEmpty());
    }
}
