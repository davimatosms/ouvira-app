package app.ouvira.api.provider;

import java.nio.file.Path;
import java.util.List;

/** Conversões de áudio (ffmpeg). Os arquivos gerados ficam em {@code outDir}; quem chama apaga. */
public interface AudioConverter {

    /** Um pedaço do áudio para a transcrição; {@code offsetMs} é onde ele começa no áudio original. */
    record Chunk(Path file, long offsetMs) {}

    /** Duração em segundos (arredondada para cima). */
    int durationSec(Path audio);

    /** WAV 16 kHz mono, entrada da diarização. */
    Path toWav16kMono(Path audio, Path outDir);

    /** Opus em contêiner Ogg, mono, ~32 kbps: a versão leve que fica guardada para a pessoa ouvir de novo. */
    Path toOpus(Path audio, Path outDir);

    /** MP3 16 kHz mono em pedaços (~10 min, 2 s de sobreposição), cada um bem abaixo de 25 MB. */
    List<Chunk> splitForTranscription(Path audio, Path outDir);

    /**
     * Recorta {@code [fromMs, toMs]} em MP3 16 kHz mono, para a transcrição ao vivo. Sem ffmpeg (desenvolvimento)
     * devolve o próprio arquivo, e quem chama descarta o que passar do tamanho da janela.
     */
    default Path cut(Path audio, long fromMs, long toMs, Path outDir) {
        return audio;
    }
}
