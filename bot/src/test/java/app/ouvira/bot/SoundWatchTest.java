package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class SoundWatchTest {

    private static final OptionalDouble MUDO = OptionalDouble.of(Double.NEGATIVE_INFINITY);
    private static final OptionalDouble FALA = OptionalDouble.of(-12.0);

    @Test
    void avisaUmaVezDepoisDeTresSilenciosSeguidos() {
        SoundWatch w = new SoundWatch();
        assertFalse(w.record(MUDO));
        assertFalse(w.record(MUDO));
        assertTrue(w.record(MUDO));
        assertFalse(w.record(MUDO), "avisa só uma vez");
        assertEquals(4, w.silent());
        assertTrue(w.summary().contains("NÃO chegou"));
    }

    @Test
    void somNoMeioZeraASequencia() {
        SoundWatch w = new SoundWatch();
        w.record(MUDO);
        w.record(MUDO);
        w.record(FALA);
        assertFalse(w.record(MUDO));
        assertFalse(w.alerted());
        assertEquals("4 medições com alguém falando na tela, 3 em silêncio", w.summary());
    }

    @Test
    void medicaoQueFalhouNaoConta() {
        SoundWatch w = new SoundWatch();
        assertFalse(w.record(OptionalDouble.empty()));
        assertEquals(0, w.probes());
        assertEquals("nenhuma medição (ninguém apareceu falando na tela)", w.summary());
    }
}
