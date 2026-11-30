package app.ouvira.api.provider;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/** Executa um comando externo. Existe para o ffmpeg poder ser trocado por um falso nos testes. */
@FunctionalInterface
public interface CommandRunner {

    record Result(int exitCode, String output) {}

    Result run(List<String> command, Duration timeout) throws IOException, InterruptedException;

    /** Implementação real, com ProcessBuilder (stderr junto com stdout). */
    static CommandRunner processBuilder() {
        return (command, timeout) -> {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            Thread reader = Thread.ofVirtual().start(() -> {
                try {
                    String text = new String(process.getInputStream().readAllBytes());
                    synchronized (out) {
                        out.append(text.length() > 20_000 ? text.substring(text.length() - 20_000) : text);
                    }
                } catch (IOException ignored) {
                    // processo encerrado
                }
            });
            if (!process.waitFor(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                reader.join(1000);
                throw new IOException("Tempo esgotado ao executar " + command.get(0));
            }
            reader.join(2000);
            synchronized (out) {
                return new Result(process.exitValue(), out.toString());
            }
        };
    }
}
