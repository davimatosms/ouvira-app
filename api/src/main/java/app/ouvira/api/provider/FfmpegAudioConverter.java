package app.ouvira.api.provider;

import app.ouvira.api.exception.PermanentJobException;
import app.ouvira.api.model.MeetingErrorCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** ffmpeg/ffprobe via ProcessBuilder. Ligado com {@code ouvira.audio.ffmpeg-enabled=true}. */
@Component
@ConditionalOnProperty(name = "ouvira.audio.ffmpeg-enabled", havingValue = "true")
public class FfmpegAudioConverter implements AudioConverter {

    static final int CHUNK_SEC = 600;
    static final int OVERLAP_SEC = 2;
    static final long MAX_CHUNK_BYTES = 20L * 1024 * 1024;

    private final CommandRunner runner;
    private final String ffmpeg;
    private final String ffprobe;
    private final Duration timeout;

    @org.springframework.beans.factory.annotation.Autowired
    public FfmpegAudioConverter(@Value("${ouvira.audio.ffmpeg-path:ffmpeg}") String ffmpeg,
                                @Value("${ouvira.audio.ffprobe-path:ffprobe}") String ffprobe,
                                @Value("${ouvira.audio.timeout-seconds:600}") long timeoutSeconds) {
        this(CommandRunner.processBuilder(), ffmpeg, ffprobe, Duration.ofSeconds(timeoutSeconds));
    }

    FfmpegAudioConverter(CommandRunner runner, String ffmpeg, String ffprobe, Duration timeout) {
        this.runner = runner;
        this.ffmpeg = ffmpeg;
        this.ffprobe = ffprobe;
        this.timeout = timeout;
    }

    @Override
    public int durationSec(Path audio) {
        CommandRunner.Result r = exec(List.of(ffprobe, "-v", "error", "-show_entries", "format=duration",
                "-of", "default=noprint_wrappers=1:nokey=1", audio.toString()), true);
        try {
            return (int) Math.ceil(Double.parseDouble(r.output().trim()));
        } catch (NumberFormatException e) {
            throw new PermanentJobException(MeetingErrorCode.AUDIO_INVALID, "Não foi possível ler a duração do áudio. O arquivo pode estar corrompido.");
        }
    }

    @Override
    public Path toWav16kMono(Path audio, Path outDir) {
        Path out = outDir.resolve("audio-16k.wav");
        exec(List.of(ffmpeg, "-y", "-v", "error", "-i", audio.toString(), "-vn", "-ar", "16000", "-ac", "1",
                "-c:a", "pcm_s16le", out.toString()));
        return out;
    }

    @Override
    public Path toOpus(Path audio, Path outDir) {
        Path out = outDir.resolve("audio.ogg");
        exec(List.of(ffmpeg, "-y", "-v", "error", "-i", audio.toString(), "-vn", "-ac", "1",
                "-c:a", "libopus", "-b:a", "32k", out.toString()));
        return out;
    }

    @Override
    public List<Chunk> splitForTranscription(Path audio, Path outDir) {
        int total = durationSec(audio);
        List<Chunk> chunks = new ArrayList<>();
        for (int start = 0, i = 0; start < Math.max(total, 1); start += CHUNK_SEC, i++) {
            Path out = outDir.resolve("parte-%03d.mp3".formatted(i));
            exec(List.of(ffmpeg, "-y", "-v", "error", "-ss", String.valueOf(start), "-t",
                    String.valueOf(CHUNK_SEC + OVERLAP_SEC), "-i", audio.toString(), "-vn", "-ar", "16000",
                    "-ac", "1", "-c:a", "libmp3lame", "-b:a", "48k", out.toString()));
            try {
                if (Files.size(out) > MAX_CHUNK_BYTES) {
                    throw new IllegalStateException("Pedaço de áudio acima de 20 MB: " + out.getFileName());
                }
            } catch (IOException e) {
                throw new IllegalStateException("Pedaço de áudio não foi gerado: " + out.getFileName(), e);
            }
            chunks.add(new Chunk(out, start * 1000L));
        }
        return chunks;
    }

    /** Busca depois do {@code -i}: mais lenta, mas exata no WebM ao vivo, que não tem índice. */
    @Override
    public Path cut(Path audio, long fromMs, long toMs, Path outDir) {
        Path out = outDir.resolve("janela-%d-%d.mp3".formatted(fromMs, toMs));
        exec(List.of(ffmpeg, "-y", "-v", "error", "-i", audio.toString(), "-ss", seconds(fromMs), "-to", seconds(toMs),
                "-vn", "-ar", "16000", "-ac", "1", "-c:a", "libmp3lame", "-b:a", "48k", out.toString()));
        return out;
    }

    private static String seconds(long ms) {
        return "%d.%03d".formatted(ms / 1000, ms % 1000);
    }

    private CommandRunner.Result exec(List<String> command) {
        return exec(command, false);
    }

    /** {@code probe}: código de saída diferente de zero significa que o arquivo não é um áudio legível (falha permanente). */
    private CommandRunner.Result exec(List<String> command, boolean probe) {
        try {
            CommandRunner.Result r = runner.run(command, timeout);
            if (r.exitCode() != 0) {
                if (probe) {
                    throw new PermanentJobException(MeetingErrorCode.AUDIO_INVALID,
                            "Não foi possível ler este arquivo de áudio. Ele pode estar corrompido.");
                }
                throw new IllegalStateException("%s terminou com código %d: %s"
                        .formatted(command.get(0), r.exitCode(), r.output()));
            }
            return r;
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao executar " + command.get(0) + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrompido ao executar " + command.get(0), e);
        }
    }
}
