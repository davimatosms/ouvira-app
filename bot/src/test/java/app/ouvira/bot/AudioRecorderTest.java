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
}
