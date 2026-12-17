package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** O sinal de vida que o HEALTHCHECK do contêiner lê (#353). */
class HeartbeatTest {

    @TempDir
    Path dir;

    @Test
    void criaOArquivoEAtualizaAData() throws Exception {
        Path file = dir.resolve("hb");
        var agora = new AtomicReference<>(Instant.parse("2026-12-17T03:00:00Z"));
        var hb = new Heartbeat(file, agora::get);

        hb.run();
        assertTrue(Files.exists(file));
        assertEquals(agora.get(), Files.getLastModifiedTime(file).toInstant());

        agora.set(Instant.parse("2026-12-17T03:01:00Z"));
        hb.run();
        assertEquals(agora.get(), Files.getLastModifiedTime(file).toInstant());
    }

    @Test
    void falhaAoGravarNaoDerrubaORobo() {
        var hb = new Heartbeat(dir.resolve("nao-existe").resolve("hb"), Instant::now);
        hb.run();
        hb.run();
    }

    @Test
    void caminhoPadraoEPorVariavel() {
        assertEquals(Path.of(Heartbeat.DEFAULT_FILE), caminho(Map.of()));
        assertEquals(Path.of(Heartbeat.DEFAULT_FILE), caminho(Map.of("BOT_HEARTBEAT_FILE", " ")));
        assertEquals(Path.of("/data/hb"), caminho(Map.of("BOT_HEARTBEAT_FILE", "/data/hb")));
    }

    private static Path caminho(Map<String, String> env) {
        try {
            var f = Heartbeat.class.getDeclaredField("file");
            f.setAccessible(true);
            return (Path) f.get(Heartbeat.fromEnv(env));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
