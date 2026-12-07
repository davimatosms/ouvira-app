package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.service.SpeechCoach.SpeakerStats;
import app.ouvira.api.service.SpeechCoach.Turn;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SpeechCoachTest {

    private static Map<String, Integer> f(String text) {
        return SpeechCoach.countFillers(text);
    }

    private static SpeakerStats of(List<SpeakerStats> all, String speaker) {
        return all.stream().filter(s -> s.speaker().equals(speaker)).findFirst().orElseThrow();
    }

    @Test
    void contaViciosComFronteiraDePalavra() {
        Map<String, Integer> r = f("Então, tipo, a gente precisa, né, fechar isso. Na verdade, basicamente, enfim, ééé, hã.");
        assertEquals(1, r.get("então"));
        assertEquals(1, r.get("tipo"));
        assertEquals(1, r.get("né"));
        assertEquals(1, r.get("na verdade"));
        assertEquals(1, r.get("basicamente"));
        assertEquals(1, r.get("enfim"));
        assertEquals(2, r.get("ééé/hã"));
    }

    @Test
    void naoContaDentroDeOutrasPalavras() {
        assertTrue(f("O ginásio tem um sabão, uma enfimeira e o genérico tipográfico.").isEmpty());
        assertTrue(f("Nenhuma análise, só um planejamento nele.").isEmpty());
    }

    @Test
    void tipoSubstantivoNaoConta() {
        assertTrue(f("Que tipo de reunião é essa? É um tipo de teste do mesmo tipo.").isEmpty());
        assertEquals(1, f("Foi tipo assim, muito rápido.").get("tipo"));
    }

    @Test
    void entaoTemporalNaoConta() {
        assertTrue(f("Até então ninguém tinha visto, desde então mudou.").isEmpty());
        assertEquals(1, f("Então vamos começar.").get("então"));
    }

    @Test
    void aiSoComoMuletaNoInicioDaFrase() {
        assertEquals(2, f("Aí a gente viu o erro. E aí corrigimos.").get("aí"));
        assertTrue(f("Tem alguém aí? Ele mora por aí.").isEmpty());
        assertTrue(f("E aí, tudo bem pessoal?").isEmpty());
    }

    @Test
    void assimSoComoMuleta() {
        assertEquals(2, f("Assim, eu acho que sim. Foi tipo assim rápido.").get("assim"));
        assertTrue(f("Faça assim como combinamos, assim que puder, é assim mesmo.").isEmpty());
    }

    @Test
    void sabeSoComoPerguntaMuleta() {
        assertEquals(2, f("É complicado, sabe? Foi difícil, sabe.").get("sabe"));
        assertTrue(f("Ele sabe a resposta. Você sabe fazer? Não sabe.").isEmpty());
    }

    @Test
    void maiusculasEAcentosDecompostosContam() {
        assertEquals(1, f("NÉ").get("né"));
        assertEquals(1, f("né").get("né"));
    }

    @Test
    void palavrasPorMinutoEMonologo() {
        // Ana fala 60 palavras em 30 s (120 ppm): dois segmentos seguidos viram um monólogo de 30 s.
        String trinta = "palavra ".repeat(30).trim();
        List<Turn> t = List.of(
                new Turn("A", 0, 15_000, trinta),
                new Turn("A", 15_500, 30_000, trinta),
                new Turn("B", 31_000, 40_000, "ok"));
        List<SpeakerStats> r = SpeechCoach.analyze(t);
        SpeakerStats a = of(r, "A");
        assertEquals(60, a.words());
        assertEquals(29.5, a.talkSeconds());
        assertEquals(122.0, a.wordsPerMinute());
        assertEquals(30.0, a.longestMonologueSec());
        assertEquals(1, of(r, "B").words());
    }

    @Test
    void pausaLongaQuebraMonologo() {
        List<Turn> t = List.of(new Turn("A", 0, 10_000, "um"), new Turn("A", 20_000, 25_000, "dois"));
        assertEquals(10.0, of(SpeechCoach.analyze(t), "A").longestMonologueSec());
    }

    @Test
    void interrupcaoPorSobreposicaoEPorIntervaloCurto() {
        List<Turn> t = List.of(
                new Turn("A", 0, 10_000, "a"),
                new Turn("B", 9_000, 14_000, "b"),       // sobrepõe: B interrompe A
                new Turn("A", 14_200, 20_000, "a"),      // 0,2 s depois: A interrompe B
                new Turn("B", 21_000, 25_000, "b"));     // 1 s: turno normal
        List<SpeakerStats> r = SpeechCoach.analyze(t);
        assertEquals(1, of(r, "A").interruptionsMade());
        assertEquals(1, of(r, "A").interruptionsReceived());
        assertEquals(1, of(r, "B").interruptionsMade());
        assertEquals(1, of(r, "B").interruptionsReceived());
    }

    @Test
    void viciosPorMinutoUsaTempoFalado() {
        List<Turn> t = List.of(new Turn("A", 0, 30_000, "né né né tipo assim, então"));
        SpeakerStats a = of(SpeechCoach.analyze(t), "A");
        assertEquals(6, a.fillerTotal());       // né x3, tipo, assim (depois de "tipo") e então
        assertTrue(a.fillers().get(0).count() >= a.fillers().get(a.fillers().size() - 1).count());
        assertEquals(a.fillerTotal() * 2.0, a.fillersPerMinute(), 0.11);
    }

    @Test
    void semFalaNaoQuebra() {
        assertTrue(SpeechCoach.analyze(List.of()).isEmpty());
        SpeakerStats a = of(SpeechCoach.analyze(List.of(new Turn("A", 5, 5, "oi"))), "A");
        assertEquals(0.0, a.wordsPerMinute());
    }

    // ---- engajamento ----

    @Test
    void conversaEquilibradaComPerguntasEngajaMaisQueMonologo() {
        List<SpeakerStats> conversa = SpeechCoach.analyze(List.of(
                new Turn("A", 0, 10_000, "Vamos revisar o prazo da entrega, o que vocês acham disso?"),
                new Turn("B", 10_500, 20_000, "Acho que dá, mas precisamos de mais gente no projeto."),
                new Turn("A", 20_500, 22_000, "Certo."),
                new Turn("B", 22_500, 30_000, "E o orçamento, já foi aprovado ou ainda não?"),
                new Turn("A", 30_500, 40_000, "Foi aprovado ontem pela diretoria.")));
        List<SpeakerStats> monologo = SpeechCoach.analyze(List.of(
                new Turn("A", 0, 100_000, "Vou apresentar tudo sem parar, são muitos pontos importantes aqui."),
                new Turn("B", 100_200, 101_000, "Ok.")));

        var a = of(conversa, "A").engagement();
        var b = of(conversa, "B").engagement();
        assertTrue(a.score() > 60, "score A = " + a.score());
        assertTrue(b.score() > 60, "score B = " + b.score());
        assertEquals(1, a.questions());
        assertEquals(1, b.questions());
        assertEquals(1, a.acknowledgments());
        assertNotNull(b.avgResponseSec());
        assertEquals(0.5, b.avgResponseSec(), 0.01);
        assertFalse(a.reasons().isEmpty());

        var dominante = of(monologo, "A").engagement();
        assertTrue(dominante.score() < a.score());
        assertTrue(SpeechCoach.meetingEngagement(monologo).score() < SpeechCoach.meetingEngagement(conversa).score());
        assertEquals("baixo", SpeechCoach.meetingEngagement(monologo).level());
    }

    @Test
    void interrupcoesDemaisDescontamEPontuacaoFicaEntreZeroECem() {
        java.util.List<Turn> t = new java.util.ArrayList<>();
        int ms = 0;
        for (int i = 0; i < 12; i++) {
            t.add(new Turn(i % 2 == 0 ? "A" : "B", ms, ms + 4_000, "falando um pouco sobre o assunto do dia"));
            ms += 3_900;   // cada turno começa antes de o anterior acabar
        }
        for (SpeakerStats s : SpeechCoach.analyze(t)) {
            assertTrue(s.engagement().score() >= 0 && s.engagement().score() <= 100);
            assertTrue(s.engagement().reasons().stream().anyMatch(r -> r.startsWith("Interrompeu")));
        }
    }

    @Test
    void umFalanteSoNaoQuebraNemGanhaPontosDeEquilibrio() {
        List<SpeakerStats> solo = SpeechCoach.analyze(List.of(new Turn("A", 0, 30_000, "Gravando uma nota para mim.")));
        var e = of(solo, "A").engagement();
        assertNull(e.avgResponseSec());
        assertTrue(e.score() <= 30);
        var m = SpeechCoach.meetingEngagement(solo);
        assertEquals("baixo", m.level());
        assertTrue(m.reasons().get(0).contains("Só uma pessoa"));
    }

    @Test
    void semFalasOEngajamentoDaReuniaoEVazio() {
        assertEquals(0, SpeechCoach.meetingEngagement(List.of()).score());
    }
}
