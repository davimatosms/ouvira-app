package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import com.microsoft.playwright.Browser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** O login da conta Google do robô (#405), lido do arquivo de estado do navegador. */
class GoogleSessionTest {

    static final Instant NOW = Instant.parse("2026-12-17T15:00:00Z");

    @TempDir
    Path dir;

    private Path state(String cookies) throws Exception {
        Path f = dir.resolve("state.json");
        Files.writeString(f, "{\"cookies\":[" + cookies + "],\"origins\":[]}");
        return f;
    }

    private static String cookie(String name, String domain, double expires) {
        return "{\"name\":\"" + name + "\",\"value\":\"x\",\"domain\":\"" + domain + "\",\"path\":\"/\",\"expires\":" + expires + "}";
    }

    @Test
    void semAVariavelOROboEntraComoConvidado() {
        GoogleSession g = GoogleSession.fromEnv(Map.of());
        assertFalse(g.configured());
        assertFalse(g.apply(new Browser.NewContextOptions(), NOW));
    }

    @Test
    void configuradaSemArquivoEstaSemLogin() {
        GoogleSession g = GoogleSession.fromEnv(Map.of("BOT_GOOGLE_STATE", dir.resolve("state.json").toString()));
        assertTrue(g.configured());
        assertFalse(g.signedIn(NOW));
        assertFalse(g.apply(new Browser.NewContextOptions(), NOW), "sem login não adianta carregar o arquivo");
    }

    @Test
    void cookieDeLoginValidoContaComoLogado() throws Exception {
        GoogleSession g = new GoogleSession(state(cookie("SID", ".google.com", NOW.getEpochSecond() + 86_400)));
        assertTrue(g.signedIn(NOW));
        Browser.NewContextOptions options = new Browser.NewContextOptions();
        assertTrue(g.apply(options, NOW));
        assertEquals(g.path(), options.storageStatePath);
    }

    @Test
    void cookieVencidoOuDeOutroSiteNaoContam() throws Exception {
        assertFalse(new GoogleSession(state(cookie("SID", ".google.com", NOW.getEpochSecond() - 1))).signedIn(NOW));
        assertFalse(new GoogleSession(state(cookie("SID", ".exemplo.com", NOW.getEpochSecond() + 86_400))).signedIn(NOW));
        assertFalse(new GoogleSession(state(cookie("NID", ".google.com", NOW.getEpochSecond() + 86_400))).signedIn(NOW));
    }

    @Test
    void cookieDeSessaoSemValidadeContaComoLogado() throws Exception {
        assertTrue(new GoogleSession(state(cookie("__Secure-1PSID", ".google.com", -1))).signedIn(NOW));
    }

    @Test
    void arquivoQuebradoNaoDerrubaORobo() throws Exception {
        Path f = dir.resolve("state.json");
        Files.writeString(f, "{nao e json");
        assertFalse(new GoogleSession(f).signedIn(NOW));
    }
}
