package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class AudioRecorderTest {

    @Test
    void cadaSessaoTemOSeuProprioSinkParaDoisRobosNaoMisturarem() {
        assertEquals(List.of("pactl", "load-module", "module-null-sink", "sink_name=ouvira_7", "sink_properties=device.description=ouvira_7"),
                AudioRecorder.createSinkCommand("ouvira_7"));
        assertNotEquals(new AudioRecorder(1, Path.of("/tmp")).sinkName(), new AudioRecorder(2, Path.of("/tmp")).sinkName());
    }

    @Test
    void oMicrofoneMudoEUmSinkProprioDaSessaoQueNaoEOGravado() {
        assertEquals("ouvira_7_mudo", AudioRecorder.micSinkName("ouvira_7"));
        assertNotEquals("ouvira_7", AudioRecorder.micSinkName("ouvira_7"));
        String gravado = String.join(" ", AudioRecorder.ffmpegCommand("ouvira_7", Path.of("/w/sessao-7.ogg")));
        assertFalse(gravado.contains("_mudo"), "o ffmpeg grava a reunião, não o microfone mudo");
    }

    @Test
    void ffmpegGravaOMonitorDoSinkEmOpusMono16k() {
        List<String> cmd = AudioRecorder.ffmpegCommand("ouvira_7", Path.of("/data/bot/work/sessao-7.ogg"));
        String joined = String.join(" ", cmd);
        assertTrue(joined.contains("-f pulse -i ouvira_7.monitor"));
        assertTrue(joined.contains("-ac 1 -ar 16000 -c:a libopus"));
        assertEquals("/data/bot/work/sessao-7.ogg", cmd.get(cmd.size() - 1));
    }

    @Test
    void arquivoDeSaidaFicaNaPastaDeTrabalho() {
        assertEquals(Path.of("/w/sessao-9.ogg"), new AudioRecorder(9, Path.of("/w")).output());
    }

    @Test
    void naoEstaGravandoAntesDeIniciar() {
        assertFalse(new AudioRecorder(1, Path.of("/tmp")).isRecording());
    }

    @Test
    @Timeout(10)
    void estaGravandoEnquantoOProcessoVive() throws Exception {
        AudioRecorder recorder = new AudioRecorder(1, Path.of("/tmp"));
        recorder.start(List.of("sleep", "30"));
        assertTrue(recorder.isRecording());
        recorder.close();
        while (recorder.isRecording()) Thread.sleep(10);
    }

    @Test
    @Timeout(10)
    void deixaDeGravarQuandoOProcessoMorreSozinho() throws Exception {
        AudioRecorder recorder = new AudioRecorder(1, Path.of("/tmp"));
        recorder.start(List.of("sh", "-c", "exit 1"));
        while (recorder.isRecording()) Thread.sleep(10);
        assertFalse(recorder.isRecording());
    }

    @Test
    void leOVolumeMaximoDaSaidaDoFfmpeg() {
        String out = """
                [Parsed_volumedetect_0 @ 0x55d] n_samples: 160000
                [Parsed_volumedetect_0 @ 0x55d] mean_volume: -35.2 dB
                [Parsed_volumedetect_0 @ 0x55d] max_volume: -12.3 dB
                """;
        assertEquals(-12.3, AudioRecorder.parseMaxVolume(out).getAsDouble(), 0.001);
        assertEquals(-91.0, AudioRecorder.parseMaxVolume("max_volume: -91.0 dB").getAsDouble(), 0.001);
        assertEquals(0.0, AudioRecorder.parseMaxVolume("max_volume: 0.0 dB").getAsDouble(), 0.001);
        assertEquals(Double.NEGATIVE_INFINITY, AudioRecorder.parseMaxVolume("max_volume: -inf dB").getAsDouble());
        assertTrue(AudioRecorder.parseMaxVolume("Invalid data found when processing input").isEmpty());
    }

    @Test
    void silencioFicaAbaixoDoLimiteEFalaFicaAcima() {
        assertTrue(-91.0 < AudioRecorder.SILENCE_DB);
        assertTrue(-12.3 >= AudioRecorder.SILENCE_DB);
    }

    @Test
    void medirOVolumeDeArquivoQueNaoExisteDevolveVazio() {
        AudioRecorder recorder = new AudioRecorder(1, Path.of("/tmp"));
        assertTrue(recorder.maxVolume(Path.of("/tmp/nao-existe-ouvira-" + System.nanoTime() + ".ogg")).isEmpty());
    }

    @Test
    void comandoDeCorteCopiaSemRecodificar() {
        List<String> cmd = AudioRecorder.trimCommand(Path.of("/tmp/a.ogg"), 71.5, Path.of("/tmp/b.ogg"));
        assertEquals(List.of("ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", "/tmp/a.ogg",
                "-t", "71.50", "-c", "copy", "/tmp/b.ogg"), cmd);
    }

    @Test
    void leADuracaoDoFfprobe() {
        assertEquals(102.34, AudioRecorder.parseDuration("102.340000\n"), 0.001);
    }

    @Test
    void corteDeVerdadeTiraOFimEDeixaAFolga(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(new java.io.File("/usr/bin/ffmpeg").canExecute(), "sem ffmpeg nesta máquina");
        Path audio = dir.resolve("a.ogg");
        Process p = new ProcessBuilder("ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-f", "lavfi", "-i",
                "sine=frequency=440:duration=60", "-ac", "1", "-ar", "16000", "-c:a", "libopus", audio.toString())
                .redirectErrorStream(true).start();
        p.getInputStream().readAllBytes();
        org.junit.jupiter.api.Assumptions.assumeTrue(p.waitFor() == 0, "ffmpeg sem libopus");

        new AudioRecorder(1, dir).trimEnd(audio, java.time.Duration.ofSeconds(32));

        Process probe = new ProcessBuilder(AudioRecorder.durationCommand(audio)).start();
        double left = AudioRecorder.parseDuration(new String(probe.getInputStream().readAllBytes()));
        assertEquals(30.0, left, 0.5, "60 s menos 32 s de espera, mais 2 s de folga");
    }

    @Test
    void corteMuitoPequenoNaoMexe(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        Path audio = dir.resolve("a.ogg");
        java.nio.file.Files.writeString(audio, "não é ogg");
        new AudioRecorder(1, dir).trimEnd(audio, java.time.Duration.ofSeconds(6));
        assertEquals("não é ogg", java.nio.file.Files.readString(audio));
    }

    @Test
    void corteQueFalhaDeixaOArquivoInteiro(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        Path audio = dir.resolve("a.ogg");
        java.nio.file.Files.writeString(audio, "não é ogg");
        new AudioRecorder(1, dir).trimEnd(audio, java.time.Duration.ofSeconds(40));
        assertEquals("não é ogg", java.nio.file.Files.readString(audio));
        assertFalse(java.nio.file.Files.exists(dir.resolve("a.ogg.corte.ogg")));
    }

    @Test
    void achaAsEntradasDeSomForaDosSinksDoOuvira() {
        String sinks = "0\tauto_null\tmodule-null-sink.c\ts16le 2ch 44100Hz\tIDLE\n"
                + "3\touvira_7\tmodule-null-sink.c\ts16le 2ch 44100Hz\tRUNNING\n"
                + "5\touvira_8\tmodule-null-sink.c\ts16le 2ch 44100Hz\tRUNNING\n";
        String inputs = "11\t0\t20\tprotocol-native.c\tfloat32le 2ch 48000Hz\n"   // no padrão: ninguém grava
                + "12\t3\t21\tprotocol-native.c\tfloat32le 2ch 48000Hz\n"        // sessão 7: certo
                + "13\t5\t22\tprotocol-native.c\tfloat32le 2ch 48000Hz\n";       // outra sessão: não mexe
        assertEquals(List.of(), AudioRecorder.orphanInputs(sinks, inputs),
                "duas sessões gravando: a entrada perdida pode ser da outra reunião, não mexe");

        String uma = "0\tauto_null\tm\ts\tIDLE\n3\touvira_7\tm\ts\tRUNNING\n4\touvira_7_mudo\tm\ts\tIDLE\n";
        String entradas = "11\t0\t20\tp\tf\n12\t3\t21\tp\tf\n";
        assertEquals(List.of("11"), AudioRecorder.orphanInputs(uma, entradas), "uma sessão só: traz o som perdido para ela");
        assertEquals(List.of(), AudioRecorder.orphanInputs(uma, ""));
    }
}
