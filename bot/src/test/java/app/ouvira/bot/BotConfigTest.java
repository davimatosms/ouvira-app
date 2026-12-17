package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BotConfigTest {

    private static final String MEET = "https://meet.google.com/abc-defg-hij";

    @Test
    void valoresPadrao() {
        BotConfig c = BotConfig.fromEnv(env("BOT_API_TOKEN", "segredo"));
        assertEquals("http://api:8080", c.apiUrl());
        assertEquals("segredo", c.apiToken());
        assertEquals(2, c.maxConcurrent());
        assertEquals(Duration.ofSeconds(5), c.pollEvery());
        assertEquals(Path.of("/data/bot/work"), c.workDir());
        assertEquals(Path.of("/data/bot/debug"), c.debugDir());
        assertFalse(c.headless(), "com Xvfb o navegador não-headless é menos detectado");
        assertEquals(BotConfig.DEFAULT_NOTICE, c.chatNotice());
        assertFalse(c.trial());
        assertEquals(Duration.ofSeconds(60), c.trialRecording());
        assertEquals(Duration.ofMinutes(5), c.trialAdmitTimeout());
        assertEquals(7, c.debugKeepDays());
    }

    @Test
    void leOsValoresDasVariaveis() {
        BotConfig c = BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "OUVIRA_API_URL", "https://api.ouvira.app",
                "BOT_MAX_CONCURRENT", "4", "BOT_POLL_SECONDS", "10", "BOT_WORK_DIR", "/w", "BOT_DEBUG_DIR", "/d",
                "BOT_HEADLESS", "true", "BOT_CHAT_NOTICE", "Olá"));
        assertEquals("https://api.ouvira.app", c.apiUrl());
        assertEquals(4, c.maxConcurrent());
        assertEquals(Duration.ofSeconds(10), c.pollEvery());
        assertEquals(Path.of("/w"), c.workDir());
        assertEquals(Path.of("/d"), c.debugDir());
        assertTrue(c.headless());
        assertEquals("Olá", c.chatNotice());
    }

    @Test
    void tiraAsBarrasDoFimDaUrlDaApi() {
        assertEquals("http://api:8080", BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "OUVIRA_API_URL", "http://api:8080/")).apiUrl());
        assertEquals("http://api:8080", BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "OUVIRA_API_URL", "http://api:8080///")).apiUrl());
    }

    @Test
    void tokenDaApiEObrigatorioForaDoEnsaio() {
        var semToken = assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env()));
        assertEquals("BOT_API_TOKEN é obrigatório (o mesmo valor da API).", semToken.getMessage());
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(env("BOT_API_TOKEN", "  ")));
    }

    @Test
    void noEnsaioNaoPrecisaDeTokenNemFalaComAApi() {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", "  " + MEET + " ", "BOT_MAX_CONCURRENT", "5",
                "OUVIRA_API_URL", "http://api:8080"));
        assertTrue(c.trial());
        assertEquals(MEET, c.trialUrl());
        assertEquals("", c.apiUrl());
        assertEquals("", c.apiToken());
        assertEquals(1, c.maxConcurrent(), "o ensaio roda uma sessão só");
    }

    @ParameterizedTest
    @ValueSource(strings = {"10", "1800"})
    void segundosDoEnsaioAceitamOsLimites(String seconds) {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_TRIAL_SECONDS", seconds));
        assertEquals(Duration.ofSeconds(Long.parseLong(seconds)), c.trialRecording());
    }

    @ParameterizedTest
    @ValueSource(strings = {"9", "1801", "-60"})
    void segundosDoEnsaioForaDosLimitesSaoRecusados(String seconds) {
        var e = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_TRIAL_SECONDS", seconds)));
        assertEquals("BOT_TRIAL_SECONDS precisa ficar entre 10 e 1800 (veio " + seconds + ").", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "30"})
    void minutosDeAdmissaoAceitamOsLimites(String minutes) {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_TRIAL_ADMIT_MINUTES", minutes));
        assertEquals(Duration.ofMinutes(Long.parseLong(minutes)), c.trialAdmitTimeout());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "31"})
    void minutosDeAdmissaoForaDosLimitesSaoRecusados(String minutes) {
        var e = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_TRIAL_ADMIT_MINUTES", minutes)));
        assertEquals("BOT_TRIAL_ADMIT_MINUTES precisa ficar entre 1 e 30 (veio " + minutes + ").", e.getMessage());
    }

    @Test
    void numeroInvalidoExplicaEmPortugues() {
        var e = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_TRIAL_SECONDS", "um minuto")));
        assertEquals("BOT_TRIAL_SECONDS precisa ser um número inteiro (veio \"um minuto\").", e.getMessage());
        var admit = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_TRIAL_ADMIT_MINUTES", "5.5")));
        assertEquals("BOT_TRIAL_ADMIT_MINUTES precisa ser um número inteiro (veio \"5.5\").", admit.getMessage());
    }

    @Test
    void valorEmBrancoUsaOPadrao() {
        BotConfig c = BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_TRIAL_SECONDS", " ", "BOT_TRIAL_ADMIT_MINUTES", ""));
        assertEquals(Duration.ofSeconds(60), c.trialRecording());
        assertEquals(Duration.ofMinutes(5), c.trialAdmitTimeout());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "14", "30"})
    void aceitaPrazoDosScreenshotsDe1A30Dias(String days) {
        assertEquals(Integer.parseInt(days), BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_DEBUG_KEEP_DAYS", days)).debugKeepDays());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "31", "-1"})
    void recusaPrazoDosScreenshotsForaDaFaixa(String days) {
        var e = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_DEBUG_KEEP_DAYS", days)));
        assertEquals("BOT_DEBUG_KEEP_DAYS precisa ficar entre 1 e 30 (veio " + days + ").", e.getMessage());
    }

    @Test
    void recusaPrazoDosScreenshotsQueNaoENumero() {
        var e = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_DEBUG_KEEP_DAYS", "sete")));
        assertEquals("BOT_DEBUG_KEEP_DAYS precisa ser um número inteiro (veio \"sete\").", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "4"})
    void aceitaDe1A4RobosAoMesmoTempo(String n) {
        assertEquals(Integer.parseInt(n), BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_MAX_CONCURRENT", n)).maxConcurrent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "5", "-1"})
    void recusaRobosAoMesmoTempoForaDaFaixa(String n) {
        var e = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_MAX_CONCURRENT", n)));
        assertEquals("BOT_MAX_CONCURRENT precisa ficar entre 1 e 4 (veio " + n + ").", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "60"})
    void aceitaIntervaloDaBuscaDe1A60Segundos(String s) {
        assertEquals(Duration.ofSeconds(Long.parseLong(s)),
                BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_POLL_SECONDS", s)).pollEvery());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "61", "-5"})
    void recusaIntervaloDaBuscaForaDaFaixa(String s) {
        var e = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_POLL_SECONDS", s)));
        assertEquals("BOT_POLL_SECONDS precisa ficar entre 1 e 60 (veio " + s + ").", e.getMessage());
    }

    @Test
    void robosEIntervaloQueNaoSaoNumeroExplicamQualVariavel() {
        var robos = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_MAX_CONCURRENT", "dois")));
        assertEquals("BOT_MAX_CONCURRENT precisa ser um número inteiro (veio \"dois\").", robos.getMessage());
        var intervalo = assertThrows(IllegalStateException.class,
                () -> BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_POLL_SECONDS", "5s")));
        assertEquals("BOT_POLL_SECONDS precisa ser um número inteiro (veio \"5s\").", intervalo.getMessage());
    }

    @Test
    void robosEIntervaloEmBrancoUsamOPadrao() {
        BotConfig c = BotConfig.fromEnv(env("BOT_API_TOKEN", "t", "BOT_MAX_CONCURRENT", " ", "BOT_POLL_SECONDS", ""));
        assertEquals(2, c.maxConcurrent());
        assertEquals(Duration.ofSeconds(5), c.pollEvery());
    }

    @Test
    void noEnsaioIgnoraOLimiteDeRobos() {
        assertEquals(1, BotConfig.fromEnv(env("BOT_TRIAL_URL", MEET, "BOT_MAX_CONCURRENT", "dois")).maxConcurrent());
    }

    private static Map<String, String> env(String... pairs) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }
}
