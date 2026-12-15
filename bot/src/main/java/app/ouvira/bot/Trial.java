package app.ouvira.bot;

import java.net.URI;
import java.util.Locale;

/** Monta a sessão do modo de ensaio a partir do link da reunião, sem a API. */
public final class Trial {

    /** Nome com que o robô entra no ensaio (o anfitrião vê "(teste)" na sala de espera). */
    public static final String BOT_NAME = "Ouvira Notetaker (teste)";

    private Trial() {}

    /** MEET, TEAMS ou ZOOM, pelo endereço do link. Outro endereço: erro com a explicação. */
    public static String platformOf(String url) {
        String host;
        try {
            URI uri = URI.create(url.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("O link precisa começar com https://");
            host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("BOT_TRIAL_URL não é um link válido de reunião: " + e.getMessage(), e);
        }
        if (host.equals("meet.google.com")) return "MEET";
        if (host.equals("teams.microsoft.com") || host.equals("teams.live.com")) return "TEAMS";
        if (host.equals("zoom.us") || host.endsWith(".zoom.us")) return "ZOOM";
        throw new IllegalArgumentException("BOT_TRIAL_URL precisa ser um link do Google Meet, do Microsoft Teams ou do Zoom (veio " + host + ").");
    }

    /** A sessão do ensaio: id pelo relógio (nome do arquivo de áudio único), plataforma pelo link. */
    public static ApiClient.Claim claim(BotConfig config, long sessionId) {
        return new ApiClient.Claim(sessionId, platformOf(config.trialUrl()), config.trialUrl().trim(), BOT_NAME, "Ensaio do robô",
                (int) Math.max(1, config.trialRecording().toMinutes()), (int) Math.max(1, config.trialAdmitTimeout().toMinutes()));
    }
}
