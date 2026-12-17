package app.ouvira.bot;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Comando {@code login-google} (#405): abre um Chromium comum, sem as marcas de automação (o Google recusa login em
 * navegador automatizado), na tela virtual que o entrypoint expõe por VNC. A pessoa entra na conta do robô e fecha a
 * janela; então o estado do navegador vai para {@code BOT_GOOGLE_STATE}. A senha só passa pela tela, nunca pelo robô.
 */
final class GoogleLogin {

    private static final Logger log = LoggerFactory.getLogger(GoogleLogin.class);

    private GoogleLogin() {}

    static int run(Map<String, String> env) throws IOException, InterruptedException {
        GoogleSession google = GoogleSession.fromEnv(env);
        if (!google.configured()) {
            log.error("BOT_GOOGLE_STATE não está definido; não há onde guardar o login.");
            return 2;
        }
        Path profile = Path.of(env.getOrDefault("BOT_GOOGLE_PROFILE", google.path().resolveSibling("profile").toString()));
        Files.createDirectories(profile);
        try (Playwright pw = Playwright.create()) {
            Process chromium = new ProcessBuilder(pw.chromium().executablePath(), "--user-data-dir=" + profile, "--no-sandbox",
                    "--no-first-run", "--no-default-browser-check", "--lang=en-US", "--window-position=0,0", "--window-size=1280,720",
                    "https://accounts.google.com/")
                    .redirectErrorStream(true).redirectOutput(Path.of("/tmp/chromium-login.log").toFile()).start();
            log.info("Navegador aberto na tela do VNC. Entre na conta Google do robô e feche a janela do navegador para salvar.");
            int code = chromium.waitFor();
            log.info("Navegador fechado (código {}); salvando o login", code);
            try (BrowserContext context = pw.chromium().launchPersistentContext(profile,
                    new BrowserType.LaunchPersistentContextOptions().setHeadless(true).setArgs(List.of("--no-sandbox")))) {
                Path tmp = google.path().resolveSibling(google.path().getFileName() + ".tmp");
                context.storageState(new BrowserContext.StorageStateOptions().setPath(tmp));
                if (!new GoogleSession(tmp).signedIn(Instant.now())) {
                    Files.deleteIfExists(tmp);
                    log.error("Não achei o login do Google no navegador. Rode login-google de novo e entre na conta antes de fechar.");
                    return 1;
                }
                Files.move(tmp, google.path(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        log.info("Login do Google salvo. O robô passa a entrar no Meet com esta conta na próxima reunião.");
        return 0;
    }
}
