package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Só roda com SHERPA_LIBS_DIR, SHERPA_MODELS_DIR e SHERPA_TEST_WAV (WAV 16 kHz mono) definidos. */
@EnabledIfEnvironmentVariable(named = "SHERPA_TEST_WAV", matches = ".+")
class SherpaDiarizerIntegrationTest {

    @Test
    void diarizaUmWavReal() {
        var d = new SherpaDiarizer(System.getenv("SHERPA_MODELS_DIR"), System.getenv("SHERPA_LIBS_DIR"), 2, 0.5f);
        List<SpeakerSegment> out = d.diarize(Path.of(System.getenv("SHERPA_TEST_WAV")));
        System.out.println("SHERPA segmentos=" + out.size() + " falantes=" + out.stream().map(SpeakerSegment::speakerId).distinct().count());
        assertFalse(out.isEmpty());
    }
}
