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

    @Test
    void nomeDoMeetVenceADiarizacao() {
        Transcript t = new Transcript("pt", "", List.of(
                new Transcript.Segment(0, 5_000, "Bom dia."),
                new Transcript.Segment(5_000, 9_000, "Bonjour."),
                new Transcript.Segment(9_000, 14_000, "Oi, Davi.")));
        // a diarização separou a mesma pessoa em dois falantes quando ela mudou de idioma
        List<SpeakerSegment> diar = List.of(
                new SpeakerSegment(0, 5_000, "SPEAKER_00"),
                new SpeakerSegment(5_000, 9_000, "SPEAKER_01"),
                new SpeakerSegment(9_000, 14_000, "SPEAKER_02"));
        List<SpeakerSegment> meet = List.of(
                new SpeakerSegment(0, 9_200, "nome:Davi Matos"),
                new SpeakerSegment(9_200, 14_000, "nome:Silvana"));

        List<Aligner.Turn> turns = Aligner.align(t, meet, diar);

        assertEquals(2, turns.size());
        assertEquals("nome:Davi Matos", turns.get(0).speakerId());
        assertEquals("Bom dia. Bonjour.", turns.get(0).text());
        assertEquals("nome:Silvana", turns.get(1).speakerId());
    }

    @Test
    void trechoSemNomeUsaONomeQueODiarizadoMaisTeve() {
        Transcript t = new Transcript("pt", "", List.of(
                new Transcript.Segment(0, 5_000, "Começo."),
                new Transcript.Segment(20_000, 25_000, "Depois, sem legenda.")));
        List<SpeakerSegment> diar = List.of(
                new SpeakerSegment(0, 5_000, "SPEAKER_00"),
                new SpeakerSegment(20_000, 25_000, "SPEAKER_00"));
        List<SpeakerSegment> meet = List.of(new SpeakerSegment(0, 5_000, "nome:Marcos"));

        List<Aligner.Turn> turns = Aligner.align(t, meet, diar);

        assertEquals(1, turns.size(), "o Meet não mostrou ninguém em 20 s, mas o SPEAKER_00 é o Marcos");
        assertEquals("nome:Marcos", turns.get(0).speakerId());
    }

    @Test
    void semNomesFicaComoAntes() {
        Transcript t = new Transcript("pt", "", List.of(new Transcript.Segment(0, 1000, "a")));
        List<SpeakerSegment> diar = List.of(new SpeakerSegment(0, 1000, "SPEAKER_03"));
        assertEquals("SPEAKER_03", Aligner.align(t, List.of(), diar).get(0).speakerId());
    }

    @Test
    void nomeDoFalante() {
        assertEquals("Davi Matos", MeetSpeakers.nameOf("nome:Davi Matos"));
        assertNull(MeetSpeakers.nameOf("SPEAKER_00"));
    }
}
