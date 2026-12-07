package app.ouvira.bot;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/** Configuração do robô, toda por variável de ambiente. */
public record BotConfig(String apiUrl, String apiToken, int maxConcurrent, Duration pollEvery, Path workDir, Path debugDir,
                        boolean headless, String chatNotice) {

    /** Texto postado no chat da reunião ao entrar (o robô se anuncia e diz como mandá-lo embora). */
    public static final String DEFAULT_NOTICE = "Ouvira está gravando esta reunião para gerar notas. "
            + "Para eu sair, digite /sair-ouvira no chat ou remova-me da chamada.";

    public static BotConfig fromEnv(Map<String, String> env) {
        String api = env.getOrDefault("OUVIRA_API_URL", "http://api:8080").replaceAll("/+$", "");
        String token = env.getOrDefault("BOT_API_TOKEN", "");
        if (token.isBlank()) throw new IllegalStateException("BOT_API_TOKEN é obrigatório (o mesmo valor da API).");
        return new BotConfig(api, token,
                Integer.parseInt(env.getOrDefault("BOT_MAX_CONCURRENT", "2")),
                Duration.ofSeconds(Long.parseLong(env.getOrDefault("BOT_POLL_SECONDS", "5"))),
                Path.of(env.getOrDefault("BOT_WORK_DIR", "/data/bot/work")),
                Path.of(env.getOrDefault("BOT_DEBUG_DIR", "/data/bot/debug")),
                // com tela virtual (Xvfb) o navegador "de verdade" é menos detectado que o modo headless
                Boolean.parseBoolean(env.getOrDefault("BOT_HEADLESS", "false")),
                env.getOrDefault("BOT_CHAT_NOTICE", DEFAULT_NOTICE));
    }
}
