package app.ouvira.bot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Captura o áudio da reunião sem depender do navegador: cada sessão ganha um "sink" virtual do PulseAudio
 * ({@code module-null-sink}); o Chromium daquela sessão toca nele (variável {@code PULSE_SINK}) e o ffmpeg grava o
 * {@code .monitor} do sink em Opus/Ogg mono 16 kHz (o que o pipeline do Ouvira consome). Por ser um sink por sessão,
 * dois robôs ao mesmo tempo não misturam o áudio. Funciona com Chromium não-headless sob Xvfb, em ARM64 e x86.
 */
public class AudioRecorder implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AudioRecorder.class);
    /** Abaixo disto, o arquivo inteiro é silêncio: o som da reunião não chegou ao gravador. */
    static final double SILENCE_DB = -60.0;
    /** Folga que fica no fim depois do corte, para não comer a última palavra. */
    static final Duration TRIM_MARGIN = Duration.ofSeconds(2);
    /** Cortes menores que isto não valem o trabalho. */
    static final Duration MIN_TRIM = Duration.ofSeconds(5);
    private static final Pattern MAX_VOLUME = Pattern.compile("max_volume:\\s*(-?inf|-?\\d+(?:\\.\\d+)?) dB");

    private final String sinkName;
    private final Path output;
    private String moduleId;
    private String micModuleId;
    private Process ffmpeg;

    public AudioRecorder(long sessionId, Path workDir) {
        this.sinkName = "ouvira_" + sessionId;
        this.output = workDir.resolve("sessao-" + sessionId + ".ogg");
    }

    public String sinkName() { return sinkName; }

    public Path output() { return output; }

    /**
     * Cria o sink e devolve o nome para o Chromium (PULSE_SINK). Chamar antes de abrir o navegador. Cria também o
     * microfone mudo da sessão ({@link #micSinkName}), para o Chromium nunca captar o próprio som da reunião.
     */
    public String createSink() throws IOException, InterruptedException {
        Files.createDirectories(output.getParent());
        moduleId = run(createSinkCommand(sinkName)).trim();
        try {
            micModuleId = run(createSinkCommand(micSinkName(sinkName))).trim();
        } catch (IOException e) {
            // sem ele o PULSE_SOURCE aponta para uma fonte que não existe e o Chromium fica sem microfone: também serve
            log.warn("Não consegui criar o microfone mudo da sessão: {}", e.getMessage());
        }
        return sinkName;
    }

    /**
     * Sink nulo que ninguém toca: o monitor dele é o microfone do Chromium ({@code PULSE_SOURCE}). Sem isso, a fonte
     * padrão do PulseAudio tende a ser o monitor do sink da sessão, e um microfone que ficou ligado na reunião
     * devolveria o som dela para todos, com eco.
     */
    public static String micSinkName(String sinkName) {
        return sinkName + "_mudo";
    }

    /** Começa a gravar (quando o robô é admitido, para não guardar o silêncio da sala de espera). */
    public void start() throws IOException {
        start(ffmpegCommand(sinkName, output));
        log.info("Gravando {} -> {}", sinkName, output);
    }

    /** Separado de {@link #start()} para testar {@link #isRecording()} com um processo qualquer no lugar do ffmpeg. */
    void start(List<String> command) throws IOException {
        ffmpeg = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }

    /** O ffmpeg está rodando? Falso antes de {@link #start()}, depois de {@link #stop()} e se ele morreu sozinho. */
    public boolean isRecording() {
        return ffmpeg != null && ffmpeg.isAlive();
    }

    /** Para o ffmpeg com "q" (fecha o arquivo direito) e devolve o arquivo, ou null se nada foi gravado. */
    public Path stop() throws InterruptedException {
        if (ffmpeg == null) return null;
        try {
            ffmpeg.getOutputStream().write('q');
            ffmpeg.getOutputStream().flush();
        } catch (IOException e) {
            log.debug("ffmpeg já tinha terminado");
        }
        if (!ffmpeg.waitFor(15, TimeUnit.SECONDS)) ffmpeg.destroyForcibly().waitFor();
        ffmpeg = null;
        try {
            return Files.exists(output) && Files.size(output) > 0 ? output : null;
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * O volume mais alto do arquivo, em dB (o {@code volumedetect} do ffmpeg), ou vazio se não deu para medir. Serve
     * para perceber a gravação que chegou em silêncio (Chromium tocando em outro lugar, PulseAudio caído).
     */
    public OptionalDouble maxVolume(Path audio) {
        try {
            OptionalDouble db = parseMaxVolume(run(volumeCommand(audio)));
            if (db.isEmpty()) log.warn("O ffmpeg não informou o volume de {}", audio);
            return db;
        } catch (IOException e) {
            log.warn("Não consegui medir o volume de {}: {}", audio, e.getMessage());
            return OptionalDouble.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return OptionalDouble.empty();
        }
    }

    /**
     * Ouve o monitor do sink da sessão por {@code seconds} segundos, ao lado da gravação, e devolve o volume máximo em
     * dB (vazio se não deu para medir). Serve para perceber, no meio da reunião, que o som da chamada não chega.
     */
    public OptionalDouble probeMaxVolume(int seconds) {
        try {
            return parseMaxVolume(run(probeCommand(sinkName, seconds)));
        } catch (IOException e) {
            log.warn("Não consegui medir o som ao vivo de {}: {}", sinkName, e.getMessage());
            return OptionalDouble.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return OptionalDouble.empty();
        }
    }

    /** Os sinks e quem toca em cada um ({@code pactl list short ...}), para o log quando o som não chega. */
    public String routingDebug() {
        try {
            return "sinks: " + run(List.of("pactl", "list", "short", "sinks")).strip().replace('\n', ';')
                    + " | entradas: " + run(List.of("pactl", "list", "short", "sink-inputs")).strip().replace('\n', ';');
        } catch (IOException e) {
            return "pactl falhou: " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "interrompido";
        }
    }

    /**
     * Quando o som não chega: entradas de som (o que o Chromium toca) que estão num sink que nenhuma sessão grava
     * (fora dos {@code ouvira_*}, em geral o padrão, quando o Chromium ignorou o PULSE_SINK) vão para o sink desta
     * sessão. Não mexe em entradas de outras sessões. Devolve quantas moveu (0 se nada a mover ou se o pactl falhou).
     */
    public int rescueOrphanInputs() {
        try {
            List<String> orphans = orphanInputs(run(List.of("pactl", "list", "short", "sinks")),
                    run(List.of("pactl", "list", "short", "sink-inputs")));
            int moved = 0;
            for (String input : orphans) {
                try {
                    run(List.of("pactl", "move-sink-input", input, sinkName));
                    moved++;
                } catch (IOException e) {
                    log.warn("Não consegui mover a entrada de som {} para {}: {}", input, sinkName, e.getMessage());
                }
            }
            return moved;
        } catch (IOException e) {
            log.warn("Não consegui ver as entradas de som para corrigir {}: {}", sinkName, e.getMessage());
            return 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 0;
        }
    }

    /**
     * Índices das entradas ({@code pactl list short sink-inputs}: índice, índice do sink, ...) cujo sink
     * ({@code pactl list short sinks}: índice, nome, ...) não é de uma sessão do Ouvira. Com mais de uma sessão
     * gravando, não devolve nada: a entrada perdida pode ser de outra reunião, e o som dela não pode cair nesta.
     */
    static List<String> orphanInputs(String sinks, String inputs) {
        java.util.Map<String, String> names = new java.util.HashMap<>();
        for (String line : sinks.split("\\R")) {
            String[] c = line.trim().split("\\s+");
            if (c.length >= 2) names.put(c[0], c[1]);
        }
        long sessions = names.values().stream().filter(n -> n.startsWith("ouvira_") && !n.endsWith("_mudo")).count();
        if (sessions != 1) return List.of();
        List<String> out = new java.util.ArrayList<>();
        for (String line : inputs.split("\\R")) {
            String[] c = line.trim().split("\\s+");
            if (c.length < 2 || !c[0].matches("\\d+")) continue;
            String sink = names.get(c[1]);
            if (sink == null || !sink.startsWith("ouvira_")) out.add(c[0]);
        }
        return out;
    }

    static List<String> probeCommand(String sinkName, int seconds) {
        return List.of("ffmpeg", "-hide_banner", "-nostats", "-f", "pulse", "-i", sinkName + ".monitor",
                "-t", String.valueOf(seconds), "-af", "volumedetect", "-f", "null", "-");
    }

    /**
     * Tira do fim do arquivo os {@code tail} de espera em silêncio (sala vazia), deixando {@link #TRIM_MARGIN} de folga.
     * Copia o Opus sem recodificar. Se algo falhar, o arquivo fica como estava: cortar é bom, perder a gravação não.
     */
    public void trimEnd(Path audio, Duration tail) {
        Duration cut = tail.minus(TRIM_MARGIN);
        if (audio == null || cut.compareTo(MIN_TRIM) < 0) return;
        Path tmp = audio.resolveSibling(audio.getFileName() + ".corte.ogg");
        try {
            double total = parseDuration(run(durationCommand(audio)));
            double keep = total - cut.toMillis() / 1000.0;
            if (keep < MIN_TRIM.toSeconds()) return;
            run(trimCommand(audio, keep, tmp));
            if (!Files.exists(tmp) || Files.size(tmp) == 0) return;
            Files.move(tmp, audio, StandardCopyOption.REPLACE_EXISTING);
            log.info("Cortei {} s de espera em silêncio do fim do áudio (fica com {} s)", Math.round(total - keep), Math.round(keep));
        } catch (IOException | RuntimeException e) {
            log.warn("Não consegui cortar o fim do áudio; envio inteiro: {}", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
                // sobra um arquivo temporário na pasta de trabalho; não atrapalha o envio
            }
        }
    }

    static List<String> durationCommand(Path audio) {
        return List.of("ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", audio.toString());
    }

    static double parseDuration(String ffprobeOutput) {
        return Double.parseDouble(ffprobeOutput.trim().lines().reduce((a, b) -> b).orElseThrow());
    }

    static List<String> trimCommand(Path audio, double keepSeconds, Path out) {
        return List.of("ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", audio.toString(),
                "-t", String.format(java.util.Locale.ROOT, "%.2f", keepSeconds), "-c", "copy", out.toString());
    }

    static List<String> volumeCommand(Path audio) {
        return List.of("ffmpeg", "-hide_banner", "-nostats", "-i", audio.toString(), "-af", "volumedetect", "-f", "null", "-");
    }

    /** Lê o {@code max_volume} da saída do {@code volumedetect}; "-inf" (silêncio digital) vira menos infinito. */
    static OptionalDouble parseMaxVolume(String ffmpegOutput) {
        Matcher m = MAX_VOLUME.matcher(ffmpegOutput);
        if (!m.find()) return OptionalDouble.empty();
        String v = m.group(1);
        return OptionalDouble.of(v.endsWith("inf") ? Double.NEGATIVE_INFINITY : Double.parseDouble(v));
    }

    /** Apaga o arquivo gravado (opt-out ou robô removido a pedido). */
    public void discard() {
        try {
            Files.deleteIfExists(output);
        } catch (IOException e) {
            log.warn("Não consegui apagar {}", output);
        }
    }

    @Override
    public void close() {
        try {
            if (ffmpeg != null) ffmpeg.destroyForcibly();
            if (moduleId != null && !moduleId.isBlank()) run(List.of("pactl", "unload-module", moduleId.trim()));
        } catch (IOException | InterruptedException e) {
            log.warn("Falha ao desfazer o sink {}: {}", sinkName, e.getMessage());
        }
        try {
            if (micModuleId != null && !micModuleId.isBlank()) run(List.of("pactl", "unload-module", micModuleId.trim()));
        } catch (IOException | InterruptedException e) {
            log.warn("Falha ao desfazer o microfone mudo {}: {}", micSinkName(sinkName), e.getMessage());
        }
        moduleId = null;
        micModuleId = null;
    }

    static List<String> createSinkCommand(String sinkName) {
        return List.of("pactl", "load-module", "module-null-sink", "sink_name=" + sinkName,
                "sink_properties=device.description=" + sinkName);
    }

    static List<String> ffmpegCommand(String sinkName, Path output) {
        List<String> cmd = new ArrayList<>(List.of("ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
                "-f", "pulse", "-i", sinkName + ".monitor",
                "-ac", "1", "-ar", "16000", "-c:a", "libopus", "-b:a", "32k", "-application", "voip"));
        cmd.add(output.toString());
        return cmd;
    }

    private static String run(List<String> command) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes());
        if (!p.waitFor(15, TimeUnit.SECONDS) || p.exitValue() != 0) {
            throw new IOException("Falhou: " + String.join(" ", command) + " -> " + out.trim());
        }
        return out;
    }
}
