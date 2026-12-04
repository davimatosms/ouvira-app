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
}
