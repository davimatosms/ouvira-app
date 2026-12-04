package app.ouvira.api.provider;

import static app.ouvira.api.provider.ProviderCalls.cut;
import static app.ouvira.api.provider.ProviderCalls.enc;

import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import app.ouvira.api.model.IntegrationType;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Slack (OAuth v2): posta o resumo (ou a lista de tarefas) num canal.
 * Escopos: {@code chat:write} e {@code chat:write.public} (postar sem entrar no canal) e
 * {@code channels:read} (listar os canais públicos para o usuário escolher).
 */
@Component
public class SlackExporter implements TaskExporter {

    static final String BASE = "https://slack.com";
    static final String SCOPES = "chat:write,chat:write.public,channels:read";
    static final int MAX_TEXT = 3500;
    private static final String SERVICE = "Slack";
    private static final Set<String> AUTH_ERRORS = Set.of("invalid_auth", "token_revoked", "token_expired",
            "account_inactive", "not_authed", "missing_scope");

    private final RestClient http;
    private final String clientId;
    private final String clientSecret;

    @Autowired
    public SlackExporter(RestClient.Builder builder,
                         @Value("${ouvira.integrations.slack.client-id:}") String clientId,
                         @Value("${ouvira.integrations.slack.client-secret:}") String clientSecret) {
        this(ProviderCalls.withTimeout(builder), clientId, clientSecret, BASE);
    }

    SlackExporter(RestClient.Builder builder, String clientId, String clientSecret, String baseUrl) {
        this.http = builder.baseUrl(baseUrl).build();
        this.clientId = clientId == null ? "" : clientId;
        this.clientSecret = clientSecret == null ? "" : clientSecret;
    }

    @Override
    public IntegrationType type() { return IntegrationType.SLACK; }

    @Override
    public boolean available() { return !clientId.isBlank() && !clientSecret.isBlank(); }

    @Override
    public String authorizationUrl(String state, String callbackUrl, String appReturnUrl) {
        return BASE + "/oauth/v2/authorize?client_id=" + enc(clientId) + "&scope=" + enc(SCOPES)
                + "&redirect_uri=" + enc(callbackUrl) + "&state=" + enc(state);
    }

    @Override
    public Connection connect(String code, String callbackUrl) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("code", code);
        form.add("redirect_uri", callbackUrl);
        JsonNode body = ProviderCalls.run(SERVICE, () -> http.post().uri("/api/oauth.v2.access")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class));
        check(body);
        String token = body.path("access_token").asText("");
        if (token.isBlank()) throw new IntegrationProviderException(Kind.FAILED, "O Slack não devolveu o acesso. Tente conectar de novo.");
        return new Connection(token, body.path("team").path("name").asText(null));
    }

    @Override
    public List<Target> targets(String token) {
        List<Target> out = new ArrayList<>();
        String cursor = "";
        for (int page = 0; page < 5; page++) {
            String uri = "/api/conversations.list?types=public_channel&exclude_archived=true&limit=200"
                    + (cursor.isEmpty() ? "" : "&cursor=" + enc(cursor));
            JsonNode body = ProviderCalls.run(SERVICE, () -> http.get().uri(uri)
                    .header("Authorization", "Bearer " + token).retrieve().body(JsonNode.class));
            check(body);
            for (JsonNode c : body.path("channels")) out.add(new Target(c.path("id").asText(), "#" + c.path("name").asText(), null));
            cursor = body.path("response_metadata").path("next_cursor").asText("");
            if (cursor.isEmpty()) break;
        }
        return out;
    }

    @Override
    public Result export(String token, String channelId, Payload p) {
        String text = p.content() == TaskExporter.Content.TAREFAS ? tasksText(p) : summaryText(p);
        JsonNode body = ProviderCalls.run(SERVICE, () -> http.post().uri("/api/chat.postMessage")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channel", channelId, "text", text, "unfurl_links", false))
                .retrieve().body(JsonNode.class));
        check(body);
        return new Result(1, null);
    }

    private static void check(JsonNode body) {
        if (body == null) throw new IntegrationProviderException(Kind.FAILED, "O Slack não respondeu como esperado. Tente de novo.");
        if (body.path("ok").asBoolean(false)) return;
        String error = body.path("error").asText("");
        if (AUTH_ERRORS.contains(error)) {
            throw new IntegrationProviderException(Kind.AUTH, "A conexão com o Slack expirou ou perdeu a permissão. Conecte de novo.");
        }
        if (error.equals("channel_not_found") || error.equals("not_in_channel") || error.equals("is_archived")) {
            throw new IntegrationProviderException(Kind.BAD_TARGET, "Não consegui postar nesse canal do Slack. Escolha outro canal ou convide o app para ele.");
        }
        if (error.equals("ratelimited")) {
            throw new IntegrationProviderException(Kind.RATE_LIMIT, "O Slack pediu para esperar um pouco. Tente de novo em instantes.");
        }
        throw new IntegrationProviderException(Kind.FAILED, "O Slack não aceitou o pedido agora. Tente de novo em instantes.");
    }

    static String summaryText(Payload p) {
        StringBuilder sb = new StringBuilder("*").append(p.meetingTitle()).append("*\n");
        if (p.meetingUrl() != null) sb.append("<").append(p.meetingUrl()).append("|Abrir no Ouvira>\n");
        sb.append("\n").append(mrkdwn(p.summaryMd()));
        if (!p.decisions().isEmpty()) {
            sb.append("\n\n*Decisões*\n");
            p.decisions().forEach(d -> sb.append("• ").append(d).append("\n"));
        }
        if (!p.tasks().isEmpty()) {
            sb.append("\n*Tarefas*\n");
            p.tasks().forEach(t -> sb.append(taskLine(t)));
        }
        return cut(sb.toString().strip(), MAX_TEXT);
    }

    static String tasksText(Payload p) {
        StringBuilder sb = new StringBuilder("*Tarefas de ").append(p.meetingTitle()).append("*\n");
        p.tasks().forEach(t -> sb.append(taskLine(t)));
        if (p.meetingUrl() != null) sb.append("<").append(p.meetingUrl()).append("|Abrir no Ouvira>");
        return cut(sb.toString().strip(), MAX_TEXT);
    }

    private static String taskLine(TaskItem t) {
        return "• " + t.text()
                + (t.owner() == null || t.owner().isBlank() ? "" : " (" + t.owner() + ")")
                + (t.due() == null ? "" : " até " + t.due()) + "\n";
    }

    /** Markdown do resumo para o mrkdwn do Slack: negrito com um asterisco, títulos em negrito, listas com bolinha. */
    static String mrkdwn(String md) {
        if (md == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String line : md.split("\\R")) {
            String l = line.stripTrailing().replace("**", "*");
            if (l.startsWith("#")) l = "*" + l.replaceFirst("^#+\\s*", "") + "*";
            else if (l.startsWith("- ")) l = "• " + l.substring(2);
            sb.append(l).append("\n");
        }
        return sb.toString().strip();
    }
}
