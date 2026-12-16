package app.ouvira.bot;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Apaga os screenshots de diagnóstico ({@code sessao-*.png}) mais velhos que o prazo, para o volume do robô não
 * crescer sem fim. Só mexe nesses arquivos: o áudio guardado depois de uma falha de envio ({@code pendente-*}) e
 * qualquer outro arquivo ficam onde estão.
 */
final class DebugCleaner {

    private static final Logger log = LoggerFactory.getLogger(DebugCleaner.class);
    static final String PATTERN = "sessao-*.png";

    private final Path dir;
    private final Duration keep;
    private final Supplier<Instant> clock;

    DebugCleaner(Path dir, Duration keep, Supplier<Instant> clock) {
        this.dir = dir;
        this.keep = keep;
        this.clock = clock;
    }

    DebugCleaner(BotConfig config) {
        this(config.debugDir(), Duration.ofDays(config.debugKeepDays()), Instant::now);
    }

    /** Apaga o que passou do prazo e devolve quantos arquivos saíram. Nunca lança: falha vira aviso no log. */
    int clean() {
        if (!Files.isDirectory(dir)) return 0;
        Instant limit = clock.get().minus(keep);
        int deleted = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, PATTERN)) {
            for (Path file : files) {
                try {
                    if (Files.isRegularFile(file) && Files.getLastModifiedTime(file).toInstant().isBefore(limit)
                            && Files.deleteIfExists(file)) deleted++;
                } catch (IOException e) {
                    log.warn("Não consegui apagar o screenshot {}: {}", file.getFileName(), e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("Não consegui ler a pasta de diagnóstico {}: {}", dir, e.getMessage());
        }
        log.info("Limpeza de diagnóstico: {} screenshot(s) com mais de {} dia(s) apagado(s) em {}", deleted, keep.toDays(), dir);
        return deleted;
    }
}
