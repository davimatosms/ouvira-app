package app.ouvira.bot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Login da conta Google do robô (#405). O Meet barra o convidado sem conta que chega por um navegador automatizado,
 * então o robô entra com uma conta própria: o estado do navegador (cookies) fica em {@code BOT_GOOGLE_STATE}, criado
 * uma vez pelo comando {@code login-google} e salvo de novo depois de cada reunião para o login não vencer.
 * Sem a variável, o robô entra como convidado sem conta, como antes. O arquivo é um segredo: nunca vai para o log.
 */
public final class GoogleSession {

    private static final Logger log = LoggerFactory.getLogger(GoogleSession.class);
    /** Cookies que só existem com a conta logada no domínio .google.com. */
    static final Set<String> LOGIN_COOKIES = Set.of("SID", "__Secure-1PSID", "__Secure-3PSID");
    static final GoogleSession NONE = new GoogleSession(null);

    private final Path state;
    private final ObjectMapper json = new ObjectMapper();

    GoogleSession(Path state) {
        this.state = state;
    }

    public static GoogleSession fromEnv(Map<String, String> env) {
        String v = env.getOrDefault("BOT_GOOGLE_STATE", "").trim();
        return v.isEmpty() ? NONE : new GoogleSession(Path.of(v));
    }

    /** Há uma conta configurada para o robô (mesmo que o login tenha vencido). */
    public boolean configured() { return state != null; }

    public Path path() { return state; }

    /** O arquivo existe e tem um cookie de login do Google que ainda não venceu. */
    public boolean signedIn(Instant now) {
        if (state == null || !Files.isRegularFile(state)) return false;
        try {
            for (JsonNode c : json.readTree(state.toFile()).path("cookies")) {
                if (!LOGIN_COOKIES.contains(c.path("name").asText())) continue;
                if (!c.path("domain").asText().endsWith("google.com")) continue;
                double expires = c.path("expires").asDouble(-1);
                if (expires <= 0 || expires > now.getEpochSecond()) return true;   // -1: cookie de sessão
            }
        } catch (IOException e) {
            log.warn("Não consegui ler o login do Google do robô: {}", e.getMessage());
        }
        return false;
    }

    /** Põe o login nas opções do navegador, se houver. Devolve se pôs. */
    public boolean apply(Browser.NewContextOptions options, Instant now) {
        if (!configured()) return false;
        if (!signedIn(now)) {
            log.error("A conta Google do robô está sem login ({}). Rode o comando login-google na VPS (docs/deploy.md).", state);
            return false;
        }
        options.setStorageStatePath(state);
        return true;
    }

    /** Salva o estado atualizado do navegador por cima do arquivo, sem deixar um arquivo pela metade. */
    public void save(BrowserContext context) {
        if (!configured()) return;
        Path tmp = state.resolveSibling(state.getFileName() + ".tmp");
        try {
            context.storageState(new BrowserContext.StorageStateOptions().setPath(tmp));
            if (!new GoogleSession(tmp).signedIn(Instant.now())) {
                log.warn("O navegador saiu da reunião sem o login do Google; mantive o login anterior");
                Files.deleteIfExists(tmp);
                return;
            }
            Files.move(tmp, state, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException e) {
            log.warn("Não consegui salvar o login do Google do robô: {}", e.getMessage());
        }
    }
}
