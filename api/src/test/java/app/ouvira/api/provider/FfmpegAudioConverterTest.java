package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.exception.PermanentJobException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FfmpegAudioConverterTest {

    @TempDir Path dir;
    final List<List<String>> calls = new ArrayList<>();

    /** Falso: ffprobe devolve a duração; ffmpeg cria o arquivo de saída (último argumento). */
    FfmpegAudioConverter converter(String duration, int exit) {
        CommandRunner runner = (cmd, timeout) -> {
            calls.add(cmd);
            if (cmd.get(0).equals("ffprobe")) return new CommandRunner.Result(exit, duration + "\n");
            if (exit == 0) Files.write(Path.of(cmd.get(cmd.size() - 1)), new byte[100]);
            return new CommandRunner.Result(exit, "erro do ffmpeg");
        };
        return new FfmpegAudioConverter(runner, "ffmpeg", "ffprobe", Duration.ofSeconds(5));
    }

    @Test
    void ffprobeComErroViraAudioInvalidoPermanente() {
        var ex = assertThrows(PermanentJobException.class, () -> converter("Failed to find two consecutive MPEG audio frames", 1)
                .durationSec(Path.of("a.mp3")));
        assertEquals(app.ouvira.api.model.MeetingErrorCode.AUDIO_INVALID, ex.getCode());
        assertEquals("Não foi possível ler este arquivo de áudio. Ele pode estar corrompido.", ex.getMessage());
    }

    @Test
    void medeADuracaoArredondandoPraCima() {
        assertEquals(1801, converter("1800.40", 0).durationSec(Path.of("a.mp3")));
    }

    @Test
    void duracaoIlegivelEPermanente() {
        assertThrows(PermanentJobException.class, () -> converter("N/A", 0).durationSec(Path.of("a.mp3")));
    }

    @Test
    void geraWav16kMono() {
        Path out = converter("10", 0).toWav16kMono(Path.of("a.webm"), dir);
        assertEquals(dir.resolve("audio-16k.wav"), out);
        List<String> cmd = calls.get(0);
        assertTrue(cmd.containsAll(List.of("-ar", "16000", "-ac", "1")));
        assertTrue(Files.exists(out));
    }

    @Test
    void recortaAJanelaAoVivoComBuscaDepoisDaEntrada() {
        Path out = converter("", 0).cut(Path.of("ao-vivo.webm"), 28_000, 60_500, dir);
        assertEquals(dir.resolve("janela-28000-60500.mp3"), out);
        List<String> cmd = calls.get(0);
        int input = cmd.indexOf("-i");
        assertTrue(cmd.indexOf("-ss") > input, "a busca vem depois do -i (WebM ao vivo não tem índice)");
        assertEquals("28.000", cmd.get(cmd.indexOf("-ss") + 1));
        assertEquals("60.500", cmd.get(cmd.indexOf("-to") + 1));
        assertTrue(cmd.containsAll(List.of("-ar", "16000", "-ac", "1", "libmp3lame")));
    }

    @Test
    void dividePedacosDe10MinutosComOffsetESobreposicao() {
        List<AudioConverter.Chunk> chunks = converter("1500", 0).splitForTranscription(Path.of("a.mp3"), dir);
        assertEquals(3, chunks.size());
        assertEquals(List.of(0L, 600_000L, 1_200_000L), chunks.stream().map(AudioConverter.Chunk::offsetMs).toList());
        List<String> second = calls.get(2);   // calls[0] = ffprobe
        assertEquals("600", second.get(second.indexOf("-ss") + 1));
        assertEquals("602", second.get(second.indexOf("-t") + 1));
    }

    @Test
    void falhaDoFfmpegViraExcecaoComASaida() {
        var ex = assertThrows(IllegalStateException.class, () -> converter("10", 1).toWav16kMono(Path.of("a"), dir));
        assertTrue(ex.getMessage().contains("erro do ffmpeg"));
    }

    @Test
    void timeoutDoRunnerViraExcecao() {
        CommandRunner runner = (cmd, t) -> { throw new IOException("Tempo esgotado"); };
        var c = new FfmpegAudioConverter(runner, "ffmpeg", "ffprobe", Duration.ofSeconds(1));
        assertThrows(IllegalStateException.class, () -> c.toWav16kMono(Path.of("a"), dir));
    }
}
