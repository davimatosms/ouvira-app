package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Modo de ensaio (BOT_TRIAL_URL): leitura das variáveis, plataforma pelo link e nenhuma chamada à API. */
class TrialTest {

    private static Map<String, String> env(String... kv) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    @Test
    void detectaAPlataformaPeloLink() {
        assertEquals("MEET", Trial.platformOf("https://meet.google.com/abc-defg-hij"));
        assertEquals("TEAMS", Trial.platformOf("https://teams.microsoft.com/l/meetup-join/19%3ameeting_x/0"));
        assertEquals("TEAMS", Trial.platformOf("https://teams.live.com/meet/9312345"));
        assertEquals("ZOOM", Trial.platformOf("https://us02web.zoom.us/j/123456789"));
        assertEquals("ZOOM", Trial.platformOf("https://zoom.us/j/123456789"));
        assertEquals("MEET", Trial.platformOf("  https://MEET.google.com/abc-defg-hij  "));
    }

    @Test
    void recusaLinkQueSoPareceDeReuniao() {
        assertThrows(IllegalArgumentException.class, () -> Trial.platformOf("https://meet.google.com.exemplo.net/abc"));
        assertThrows(IllegalArgumentException.class, () -> Trial.platformOf("https://notzoom.us/j/1"));
        assertThrows(IllegalArgumentException.class, () -> Trial.platformOf("http://meet.google.com/abc-defg-hij"));
        assertThrows(IllegalArgumentException.class, () -> Trial.platformOf("meet.google.com/abc-defg-hij"));
        assertThrows(IllegalArgumentException.class, () -> Trial.platformOf("https://exemplo.com/reuniao"));
    }

    @Test
    void comBotTrialUrlSobeSemApiNemToken() {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", "https://meet.google.com/abc-defg-hij"));
        assertTrue(c.trial());
        assertEquals("", c.apiToken());
        assertEquals("", c.apiUrl());
        assertEquals(1, c.maxConcurrent());
        assertEquals(Duration.ofSeconds(60), c.trialRecording());
        assertEquals(Duration.ofMinutes(5), c.trialAdmitTimeout());
    }

    @Test
    void leOTempoDoEnsaioEAsPastas() {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", "https://meet.google.com/abc-defg-hij", "BOT_TRIAL_SECONDS", "90",
                "BOT_TRIAL_ADMIT_MINUTES", "3", "BOT_WORK_DIR", "/w", "BOT_DEBUG_DIR", "/d"));
        assertEquals(Duration.ofSeconds(90), c.trialRecording());
        assertEquals(Duration.ofMinutes(3), c.trialAdmitTimeout());
        assertEquals(Path.of("/w"), c.workDir());
        assertEquals(Path.of("/d"), c.debugDir());
    }

    @Test
    void recusaTempoForaDoLimite() {
        String url = "https://meet.google.com/abc-defg-hij";
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", url, "BOT_TRIAL_SECONDS", "5")));
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", url, "BOT_TRIAL_SECONDS", "99999")));
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", url, "BOT_TRIAL_SECONDS", "um minuto")));
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", url, "BOT_TRIAL_ADMIT_MINUTES", "0")));
    }

    @Test
    void semBotTrialUrlContinuaExigindoOToken() {
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env()));
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", "   ")));
        BotConfig c = BotConfig.fromEnv(env("OUVIRA_API_URL", "http://api:8080/", "BOT_API_TOKEN", "t"));
        assertFalse(c.trial());
        assertEquals("http://api:8080", c.apiUrl());
        assertEquals("t", c.apiToken());
    }

    @Test
    void ensaioNuncaUsaAApiClient() {
        BotConfig trial = BotConfig.fromEnv(env("BOT_TRIAL_URL", "https://meet.google.com/abc-defg-hij"));
        SessionBackend backend = Main.backendFor(trial);
        assertInstanceOf(TrialBackend.class, backend);
        assertFalse(backend instanceof ApiClient);
        assertTrue(backend.keepsAudio());

        BotConfig real = BotConfig.fromEnv(env("BOT_API_TOKEN", "t"));
        assertInstanceOf(ApiClient.class, Main.backendFor(real));
        assertFalse(Main.backendFor(real).keepsAudio());
    }

    @Test
    void oBackendDoEnsaioNaoPedeParaPararNemEnviaNada() throws Exception {
        TrialBackend b = new TrialBackend();
        assertFalse(b.report(1, "GRAVANDO", null));
        assertEquals(0, b.uploadAudio(1, Path.of("/w/sessao-1.ogg")));
        assertDoesNotThrow(() -> b.optOut(1));
    }

    @Test
    void aSessaoDoEnsaioEntraComONomeDeTeste() {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", "https://teams.live.com/meet/9312345", "BOT_TRIAL_SECONDS", "120"));
        ApiClient.Claim claim = Trial.claim(c, 42);
        assertEquals(42, claim.sessionId());
        assertEquals("TEAMS", claim.platform());
        assertEquals("https://teams.live.com/meet/9312345", claim.meetingUrl());
        assertEquals("Ouvira Notetaker (teste)", claim.botName());
        assertEquals(2, claim.maxMinutes());
    }

    @Test
    void linkInvalidoEncerraOEnsaioComErro() {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", "https://exemplo.com/reuniao"));
        assertEquals(2, Main.runTrial(c));
        BotConfig zoom = BotConfig.fromEnv(env("BOT_TRIAL_URL", "https://zoom.us/j/123"));
        assertEquals(2, Main.runTrial(zoom));
    }
}
