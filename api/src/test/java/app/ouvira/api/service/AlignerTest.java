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

    // ---- tempo por palavra (#514) ----

    /** Um trecho com uma palavra a cada meio segundo. */
    private static Transcript palavras(String texto) {
        List<Transcript.Word> words = new java.util.ArrayList<>();
        for (String w : texto.split(" ")) words.add(new Transcript.Word(words.size() * 500L, words.size() * 500L + 450, w));
        return new Transcript("pt", texto, List.of(new Transcript.Segment(0, words.size() * 500L, texto, words)));
    }

    private static SpeakerSegment fala(long de, long ate, String quem) {
        return new SpeakerSegment(de, ate, quem);
    }

    private static List<String> falas(List<Aligner.Turn> turns) {
        return turns.stream().map(t -> t.speakerId().replace("nome:", "") + ": " + t.text()).toList();
    }

    @Test
    void cortaOTrechoOndeOFalanteMudaSemPerderAPontuacao() {
        Transcript t = palavras("Fechamos o prazo? Sim, fica para sexta.");
        List<SpeakerSegment> meet = List.of(fala(0, 1_500, "nome:Ana"), fala(1_500, 3_500, "nome:Bruno"));

        List<Aligner.Turn> turns = Aligner.align(t, meet, List.of());

        assertEquals(List.of("Ana: Fechamos o prazo?", "Bruno: Sim, fica para sexta."), falas(turns));
        assertEquals(1_500, turns.get(1).startMs());
        assertEquals(3_500, turns.get(1).endMs());
    }

    @Test
    void semNomesAVozTambemCortaOTrecho() {
        Transcript t = palavras("Fechamos o prazo? Sim, fica para sexta.");
        List<SpeakerSegment> diar = List.of(fala(0, 1_500, "SPEAKER_00"), fala(1_500, 3_500, "SPEAKER_01"));
        assertEquals(List.of("SPEAKER_00: Fechamos o prazo?", "SPEAKER_01: Sim, fica para sexta."),
                falas(Aligner.align(t, diar)));
    }

    @Test
    void respostaCurtaSustentadaPeloNomeSobrevive() {
        Transcript t = palavras("então vamos fechar assim sim então mando hoje mesmo");
        List<SpeakerSegment> meet = List.of(fala(0, 2_000, "nome:Ana"), fala(2_000, 2_500, "nome:Bruno"),
                fala(2_500, 4_500, "nome:Ana"));
        assertEquals(List.of("Ana: então vamos fechar assim", "Bruno: sim", "Ana: então mando hoje mesmo"),
                falas(Aligner.align(t, meet, List.of())));
    }

    @Test
    void umaPalavraDeRuidoDaVozNaoViraTurno() {
        Transcript t = palavras("a gente precisa fechar isso ainda nesta semana");
        List<SpeakerSegment> diar = List.of(fala(0, 1_500, "SPEAKER_00"), fala(1_500, 2_000, "SPEAKER_07"),
                fala(2_000, 4_000, "SPEAKER_00"));
        assertEquals(List.of("SPEAKER_00: a gente precisa fechar isso ainda nesta semana"), falas(Aligner.align(t, diar)));
    }

    @Test
    void nomeQueApagaAtrasadoNaoLevaAPrimeiraPalavraDoOutro() {
        Transcript t = palavras("eu acho melhor deixar para sexta.");
        List<SpeakerSegment> meet = List.of(fala(0, 400, "nome:Ana"), fala(400, 3_000, "nome:Bruno"));
        assertEquals(List.of("Bruno: eu acho melhor deixar para sexta."), falas(Aligner.align(t, meet, List.of())));
    }

    @Test
    void comDoisNomesAoMesmoTempoAVozDesempata() {
        Transcript t = palavras("Fechamos o prazo? Sim, fica para sexta.");
        // o Meet deixou a Ana acesa até o fim; a voz mostra que ela parou em 1,5 s
        List<SpeakerSegment> meet = List.of(fala(0, 3_500, "nome:Ana"), fala(1_000, 3_500, "nome:Bruno"),
                fala(10_000, 15_000, "nome:Ana"), fala(20_000, 25_000, "nome:Bruno"));
        List<SpeakerSegment> diar = List.of(fala(0, 1_500, "SPEAKER_00"), fala(1_500, 3_500, "SPEAKER_01"),
                fala(10_000, 15_000, "SPEAKER_00"), fala(20_000, 25_000, "SPEAKER_01"));
        assertEquals(List.of("Ana: Fechamos o prazo?", "Bruno: Sim, fica para sexta."), falas(Aligner.align(t, meet, diar)));
    }

    @Test
    void comNomesOGrupoMinusculoViraONomeMaisProximo() {
        Transcript t = new Transcript("pt", "", List.of(new Transcript.Segment(0, 100_000, "Começo."),
                new Transcript.Segment(100_500, 103_000, "Resto."), new Transcript.Segment(110_000, 200_000, "Fim.")));
        List<SpeakerSegment> meet = List.of(fala(0, 100_000, "nome:Ana"), fala(110_000, 200_000, "nome:Bruno"));
        List<SpeakerSegment> diar = List.of(fala(0, 100_000, "SPEAKER_00"), fala(100_500, 103_000, "SPEAKER_39"),
                fala(110_000, 200_000, "SPEAKER_01"));
        assertEquals(List.of("Ana: Começo. Resto.", "Bruno: Fim."), falas(Aligner.align(t, meet, diar)));
    }

    @Test
    void vozQueFalouBastanteSemNomeContinuaSeparada() {
        List<SpeakerSegment> meet = List.of(fala(0, 100_000, "nome:Ana"));
        List<SpeakerSegment> diar = List.of(fala(0, 100_000, "SPEAKER_00"), fala(101_000, 113_000, "SPEAKER_01"));
        assertEquals(diar, Aligner.absorbTiny(diar, meet));
    }

    @Test
    void semNomesQuemFalouPoucoNaoSome() {
        List<SpeakerSegment> pouco = List.of(fala(0, 60_000, "SPEAKER_00"), fala(60_100, 61_300, "SPEAKER_01"),
                fala(61_400, 90_000, "SPEAKER_00"), fala(91_000, 91_700, "SPEAKER_02"), fala(92_500, 99_000, "SPEAKER_00"));
        assertEquals(pouco, Aligner.absorbTiny(pouco, List.of()));
    }

    @Test
    void semNomesSoSomeOFragmentoPresoNaFalaDeUmaPessoa() {
        List<SpeakerSegment> diar = List.of(fala(0, 60_000, "SPEAKER_00"), fala(60_100, 60_500, "SPEAKER_09"),
                fala(60_600, 90_000, "SPEAKER_00"));
        assertEquals("SPEAKER_00", Aligner.absorbTiny(diar, List.of()).get(1).speakerId());
    }

    @Test
    void semNomesOGrupoMinusculoNaoCortaAFalaDeOutroMasFicaComOTrechoQueEraDele() {
        List<SpeakerSegment> diar = List.of(fala(0, 2_000, "SPEAKER_00"), fala(2_000, 4_000, "SPEAKER_09"),
                fala(10_000, 12_000, "SPEAKER_09"), fala(20_000, 200_000, "SPEAKER_00"));
        Transcript t = palavras("a gente precisa fechar isso ainda hoje ou amanhã cedo");
        Transcript comSim = new Transcript("pt", "", List.of(t.segments().get(0), new Transcript.Segment(10_000, 12_000, "Sim.",
                List.of(new Transcript.Word(10_200, 10_600, "Sim.")))));
        assertEquals(List.of("SPEAKER_00: a gente precisa fechar isso ainda hoje ou amanhã cedo", "SPEAKER_09: Sim."),
                falas(Aligner.align(comSim, List.of(diar.get(0), fala(2_000, 3_900, "SPEAKER_09"), diar.get(2), diar.get(3)))));
    }

    /** {@code texto} com as palavras espalhadas por igual entre {@code de} e {@code ate}. */
    private static Transcript.Segment trecho(long de, long ate, String texto) {
        String[] p = texto.split(" ");
        List<Transcript.Word> words = new java.util.ArrayList<>();
        for (int i = 0; i < p.length; i++) {
            words.add(new Transcript.Word(de + (ate - de) * i / p.length, de + (ate - de) * (i + 1) / p.length, p[i]));
        }
        return new Transcript.Segment(de, ate, texto, words);
    }

    @Test
    void sobraAbsorvidaNaoDesligaOCorteDaPessoaQueARecebeu() {
        List<SpeakerSegment> meet = List.of(fala(0, 60_000, "nome:Ana"), fala(65_000, 125_000, "nome:Bruno"),
                fala(130_000, 136_000, "nome:Ana"), fala(136_000, 140_000, "nome:Bruno"));
        List<SpeakerSegment> diar = List.of(fala(0, 60_000, "SPEAKER_00"), fala(60_500, 61_500, "SPEAKER_39"),
                fala(65_000, 125_000, "SPEAKER_01"), fala(130_000, 136_000, "SPEAKER_00"), fala(136_000, 140_000, "SPEAKER_01"));
        Transcript t = new Transcript("pt", "", List.of(trecho(130_000, 140_000, "eu acho que vale a pena. Discordo, custa caro demais")));
        assertEquals(List.of("Ana: eu acho que vale a pena.", "Bruno: Discordo, custa caro demais"), falas(Aligner.align(t, meet, diar)));
    }

    @Test
    void vozSemNomeLongeDeTodosContinuaFalanteProprio() {
        List<SpeakerSegment> meet = List.of(fala(0, 300_000, "nome:Ana"));
        List<SpeakerSegment> diar = List.of(fala(0, 300_000, "SPEAKER_00"), fala(600_000, 608_000, "SPEAKER_01"));
        Transcript t = new Transcript("pt", "", List.of(trecho(0, 300_000, "Bom dia."), trecho(600_000, 608_000, "Cheguei agora, desculpem.")));
        assertEquals(List.of("Ana: Bom dia.", "SPEAKER_01: Cheguei agora, desculpem."), falas(Aligner.align(t, meet, diar)));
    }

    @Test
    void grupoComUmaFalaLongeDeTodosNaoEDivididoComOVizinho() {
        List<SpeakerSegment> meet = List.of(fala(0, 300_000, "nome:Ana"));
        List<SpeakerSegment> diar = List.of(fala(0, 300_000, "SPEAKER_00"), fala(300_500, 302_000, "SPEAKER_01"),
                fala(600_000, 604_000, "SPEAKER_01"));
        assertEquals(diar, Aligner.absorbTiny(diar, meet));
    }

    @Test
    void palavraComTempoForaDoTrechoNaoTiraOsTurnosDeOrdem() {
        Transcript.Segment primeiro = new Transcript.Segment(5_000, 10_000, "um dois tres quatro. cinco seis sete", List.of(
                new Transcript.Word(4_600, 5_500, "um"), new Transcript.Word(6_000, 6_500, "dois"),
                new Transcript.Word(7_000, 7_500, "tres"), new Transcript.Word(8_000, 8_500, "quatro."),
                new Transcript.Word(10_200, 10_400, "cinco"), new Transcript.Word(10_450, 10_600, "seis"),
                new Transcript.Word(10_700, 10_900, "sete")));
        Transcript t = new Transcript("pt", "", List.of(primeiro, trecho(10_000, 14_000, "oito nove dez onze")));
        List<SpeakerSegment> meet = List.of(fala(0, 9_000, "nome:Ana"), fala(9_000, 11_000, "nome:Bruno"), fala(11_000, 14_000, "nome:Ana"));

        List<Aligner.Turn> turns = Aligner.align(t, meet, List.of());

        assertEquals("um dois tres quatro. cinco seis sete oito nove dez onze",
                String.join(" ", turns.stream().map(Aligner.Turn::text).toList()), "nenhuma palavra some");
        assertEquals("Bruno: cinco seis sete", falas(turns).get(1));
        assertTrue(turns.get(1).startMs() < 10_000 && turns.get(1).endMs() <= 10_000, "o pedaço não sai do trecho: " + turns);
        for (int i = 1; i < turns.size(); i++) assertTrue(turns.get(i - 1).startMs() < turns.get(i).startMs(), "fora de ordem: " + turns);
    }
}
