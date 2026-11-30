package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.provider.Transcript;
import java.util.List;
import org.junit.jupiter.api.Test;

class AlignerTest {

    @Test
    void escolheOFalanteComMaiorSobreposicaoEJuntaTurnosSeguidos() {
        Transcript t = new Transcript("pt", "", List.of(
                new Transcript.Segment(0, 10_000, "Oi."),
                new Transcript.Segment(10_000, 20_000, "Tudo bem?"),
                new Transcript.Segment(20_000, 30_000, "Tudo.")));
        List<SpeakerSegment> sp = List.of(
                new SpeakerSegment(0, 21_000, "SPEAKER_00"),
                new SpeakerSegment(21_000, 30_000, "SPEAKER_01"));

        List<Aligner.Turn> turns = Aligner.align(t, sp);

        assertEquals(2, turns.size());
        assertEquals("SPEAKER_00", turns.get(0).speakerId());
        assertEquals("Oi. Tudo bem?", turns.get(0).text());
        assertEquals(20_000, turns.get(0).endMs());
        assertEquals("SPEAKER_01", turns.get(1).speakerId());
    }

    @Test
    void semSobreposicaoUsaOFalanteAnteriorOuPadrao() {
        Transcript t = new Transcript("pt", "", List.of(new Transcript.Segment(0, 1000, "a")));
        assertEquals("SPEAKER_00", Aligner.align(t, List.of()).get(0).speakerId());
    }
}
