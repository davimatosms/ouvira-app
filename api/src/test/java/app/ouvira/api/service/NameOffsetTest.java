package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.provider.SpeakerSegment;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class NameOffsetTest {

    /** Dez minutos de falas de 1 a 9 s com pausas de 0,3 a 3 s. */
    private static List<SpeakerSegment> conversa(int seed) {
        Random r = new Random(seed);
        List<SpeakerSegment> out = new ArrayList<>();
        long t = 12_000;
        while (t < 600_000) {
            long end = t + 1_000 + r.nextInt(8_000);
            out.add(new SpeakerSegment(t, end, "SPEAKER_0" + r.nextInt(3)));
            t = end + 300 + r.nextInt(2_700);
        }
        return out;
    }

    /** Os nomes da mesma conversa: o Meet acende 0,3 s depois e apaga 0,6 s depois da voz; {@code ms} é o erro de relógio. */
    private static List<SpeakerSegment> nomes(List<SpeakerSegment> voz, long ms) {
        return voz.stream().map(v -> new SpeakerSegment(v.startMs() + 300 + ms, v.endMs() + 600 + ms,
                "nome:" + v.speakerId())).toList();
    }

    @Test
    void nomesAdiantadosSeisSegundosVoltamParaOLugarSomandoOTempo() {
        List<SpeakerSegment> voz = conversa(1);
        List<SpeakerSegment> adiantados = nomes(voz, -6_300);

        NameOffset.Result r = NameOffset.find(adiantados, voz);

        assertEquals(6_300, r.shiftMs(), 700);
        long corrigido = NameOffset.shift(adiantados, r.shiftMs()).get(0).startMs();
        assertEquals(voz.get(0).startMs(), corrigido, 700, "os nomes andam para a frente");
    }

    @Test
    void nomesNoLugarNaoSaoMexidos() {
        List<SpeakerSegment> voz = conversa(2);
        List<SpeakerSegment> certos = nomes(voz, 0);
        int shift = NameOffset.find(certos, voz).shiftMs();
        assertEquals(0, shift);
        assertSame(certos, NameOffset.shift(certos, shift));
    }

    @Test
    void semEvidenciaClaraNaoMexe() {
        for (int seed = 0; seed < 50; seed++) {
            assertEquals(0, NameOffset.find(nomes(conversa(100 + seed), 0), conversa(200 + seed)).shiftMs(), "conversas sem relação, " + seed);
        }
    }

    @Test
    void semNomesSemVozOuAudioCurtoNaoTentaCorrigir() {
        List<SpeakerSegment> voz = conversa(3);
        assertNull(NameOffset.find(List.of(), voz));
        assertNull(NameOffset.find(nomes(voz, -6_000), List.of()));
        List<SpeakerSegment> curta = voz.stream().filter(v -> v.endMs() < 100_000).toList();
        assertNull(NameOffset.find(nomes(curta, -6_000), curta));
    }
}
