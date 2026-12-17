package app.ouvira.bot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sinal de vida do robô: atualiza a data de um arquivo a cada volta saudável do laço. O {@code HEALTHCHECK} do
 * contêiner olha essa data e marca o robô como {@code unhealthy} quando ela fica velha (#353). Falha ao gravar
 * nunca derruba o robô: só avisa no log, uma vez.
 */
final class Heartbeat implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(Heartbeat.class);
    static final String DEFAULT_FILE = "/tmp/bot-heartbeat";

    private final Path file;
    private final Supplier<Instant> clock;
    private boolean warned;

    Heartbeat(Path file, Supplier<Instant> clock) {
        this.file = file;
        this.clock = clock;
    }

    static Heartbeat fromEnv(java.util.Map<String, String> env) {
        String path = env.getOrDefault("BOT_HEARTBEAT_FILE", DEFAULT_FILE).trim();
        return new Heartbeat(Path.of(path.isEmpty() ? DEFAULT_FILE : path), Instant::now);
    }

    @Override
    public void run() {
        try {
            if (Files.notExists(file)) Files.createFile(file);
            Files.setLastModifiedTime(file, FileTime.from(clock.get()));
            warned = false;
        } catch (IOException | RuntimeException e) {
            if (!warned) log.warn("Não consegui gravar o sinal de vida em {}: {}", file, e.getMessage());
            warned = true;
        }
    }
}
