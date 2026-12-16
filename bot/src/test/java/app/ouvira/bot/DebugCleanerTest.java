package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DebugCleanerTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    @TempDir
    Path dir;

    private Path file(String name, Duration age) throws IOException {
        Path f = Files.writeString(dir.resolve(name), "x");
        Files.setLastModifiedTime(f, FileTime.from(NOW.minus(age)));
        return f;
    }

    private DebugCleaner cleaner(Path where) {
        return new DebugCleaner(where, Duration.ofDays(7), () -> NOW);
    }

    @Test
    void apagaSoOsScreenshotsMaisVelhosQueOPrazo() throws IOException {
        Path velho = file("sessao-1-entrou-100.png", Duration.ofDays(8));
        Path novo = file("sessao-2-entrou-200.png", Duration.ofDays(6));
        assertEquals(1, cleaner(dir).clean());
        assertFalse(Files.exists(velho));
        assertTrue(Files.exists(novo));
    }

    @Test
    void nuncaApagaAudioPendenteNemOutrosArquivos() throws IOException {
        Path pendente = file("pendente-sessao-3.ogg", Duration.ofDays(90));
        Path pendentePng = file("pendente-sessao-3.png", Duration.ofDays(90));
        Path outro = file("anotacoes.txt", Duration.ofDays(90));
        Path sessaoOgg = file("sessao-4.ogg", Duration.ofDays(90));
        assertEquals(0, cleaner(dir).clean());
        assertTrue(Files.exists(pendente));
        assertTrue(Files.exists(pendentePng));
        assertTrue(Files.exists(outro));
        assertTrue(Files.exists(sessaoOgg));
    }

    @Test
    void naoEntraEmSubpasta() throws IOException {
        Path sub = Files.createDirectory(dir.resolve("sessao-pasta.png"));
        Files.setLastModifiedTime(sub, FileTime.from(NOW.minus(Duration.ofDays(30))));
        assertEquals(0, cleaner(dir).clean());
        assertTrue(Files.isDirectory(sub));
    }

    @Test
    void pastaQueNaoExisteNaoDerrubaORobo() {
        assertEquals(0, assertDoesNotThrow(() -> cleaner(dir.resolve("nao-existe")).clean()));
    }

    @Test
    void usaOPrazoDaConfiguracao() throws IOException {
        file("sessao-5-x-1.png", Duration.ofDays(3));
        BotConfig config = BotConfig.fromEnv(java.util.Map.of("BOT_API_TOKEN", "t", "BOT_DEBUG_DIR", dir.toString(),
                "BOT_DEBUG_KEEP_DAYS", "2"));
        DebugCleaner c = new DebugCleaner(config.debugDir(), Duration.ofDays(config.debugKeepDays()), () -> NOW);
        assertEquals(1, c.clean());
    }
}
