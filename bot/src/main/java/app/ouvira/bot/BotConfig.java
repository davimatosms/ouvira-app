package app.ouvira.bot;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/** Configuração do robô, toda por variável de ambiente. */
public record BotConfig(String apiUrl, String apiToken, int maxConcurrent, Duration pollEvery, Path workDir, Path debugDir,
                        boolean headless, String chatNotice, String trialUrl, Duration trialRecording, Duration trialAdmitTimeout) {

    /** Texto postado no chat da reunião ao entrar (o robô se anuncia e diz como mandá-lo embora). */
    public static final String DEFAULT_NOTICE = "Ouvira está gravando esta reunião para gerar notas. "
            + "Para eu sair, digite /sair-ouvira no chat ou remova-me da chamada.";

    /** Ensaio: padrão de 60 s gravando e 5 min esperando a admissão. */
    static final long TRIAL_SECONDS_DEFAULT = 60, TRIAL_SECONDS_MAX = 1800, TRIAL_ADMIT_MINUTES_DEFAULT = 5;

    /** Modo de ensaio: entra no link de {@code BOT_TRIAL_URL}, grava e guarda o áudio local, sem falar com a API. */
    public boolean trial() { return trialUrl != null && !trialUrl.isBlank(); }

    public static BotConfig fromEnv(Map<String, String> env) {
        String trialUrl = env.getOrDefault("BOT_TRIAL_URL", "").trim();
        boolean trial = !trialUrl.isBlank();
        String api = trial ? "" : env.getOrDefault("OUVIRA_API_URL", "http://api:8080").replaceAll("/+$", "");
        String token = trial ? "" : env.getOrDefault("BOT_API_TOKEN", "");
        if (!trial && token.isBlank()) throw new IllegalStateException("BOT_API_TOKEN é obrigatório (o mesmo valor da API).");
        long seconds = parse(env, "BOT_TRIAL_SECONDS", TRIAL_SECONDS_DEFAULT);
        if (seconds < 10 || seconds > TRIAL_SECONDS_MAX)
            throw new IllegalStateException("BOT_TRIAL_SECONDS precisa ficar entre 10 e " + TRIAL_SECONDS_MAX + " (veio " + seconds + ").");
        long admitMinutes = parse(env, "BOT_TRIAL_ADMIT_MINUTES", TRIAL_ADMIT_MINUTES_DEFAULT);
        if (admitMinutes < 1 || admitMinutes > 30)
            throw new IllegalStateException("BOT_TRIAL_ADMIT_MINUTES precisa ficar entre 1 e 30 (veio " + admitMinutes + ").");
        return new BotConfig(api, token,
                trial ? 1 : Integer.parseInt(env.getOrDefault("BOT_MAX_CONCURRENT", "2")),
                Duration.ofSeconds(Long.parseLong(env.getOrDefault("BOT_POLL_SECONDS", "5"))),
                Path.of(env.getOrDefault("BOT_WORK_DIR", "/data/bot/work")),
                Path.of(env.getOrDefault("BOT_DEBUG_DIR", "/data/bot/debug")),
                // com tela virtual (Xvfb) o navegador "de verdade" é menos detectado que o modo headless
                Boolean.parseBoolean(env.getOrDefault("BOT_HEADLESS", "false")),
                env.getOrDefault("BOT_CHAT_NOTICE", DEFAULT_NOTICE),
                trialUrl, Duration.ofSeconds(seconds), Duration.ofMinutes(admitMinutes));
    }

    private static long parse(Map<String, String> env, String name, long fallback) {
        String v = env.getOrDefault(name, "").trim();
        if (v.isEmpty()) return fallback;
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            throw new IllegalStateException(name + " precisa ser um número inteiro (veio \"" + v + "\").", e);
        }
    }
}
