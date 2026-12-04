package app.ouvira.api.provider;

import static app.ouvira.api.provider.ProviderCalls.cut;
import static app.ouvira.api.provider.ProviderCalls.enc;

import app.ouvira.api.model.IntegrationType;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Trello (token do usuário pelo fluxo de autorização do Trello): cria cards numa lista.
 * O Trello devolve o token no fragmento (#token=...) da URL de retorno, então quem o lê é o front,
 * que o repassa para {@code POST /api/integrations/trello/token}.
 */
@Component
public class TrelloExporter implements TaskExporter {

    static final String BASE = "https://api.trello.com";
    static final int MAX_TASKS = 50;
    static final int MAX_DESC = 16000;
    private static final String SERVICE = "Trello";

    private final RestClient http;
    private final String apiKey;

    @Autowired
    public TrelloExporter(RestClient.Builder builder, @Value("${ouvira.integrations.trello.api-key:}") String apiKey) {
        this(ProviderCalls.withTimeout(builder), apiKey, BASE);
    }

    TrelloExporter(RestClient.Builder builder, String apiKey, String baseUrl) {
        this.http = builder.baseUrl(baseUrl).build();
        this.apiKey = apiKey == null ? "" : apiKey;
    }

    @Override
    public IntegrationType type() { return IntegrationType.TRELLO; }

    @Override
    public boolean available() { return !apiKey.isBlank(); }

    @Override
    public String authorizationUrl(String state, String callbackUrl, String appReturnUrl) {
        return BASE.replace("api.", "") + "/1/authorize?expiration=never&name=Ouvira&scope=read,write"
                + "&response_type=token&key=" + enc(apiKey) + "&callback_method=fragment&return_url=" + enc(appReturnUrl);
    }

    @Override
    public Connection connect(String token, String callbackUrl) {
        JsonNode me = ProviderCalls.run(SERVICE, () -> http.get().uri("/1/members/me?fields=fullName,username")
                .header("Authorization", auth(token)).retrieve().body(JsonNode.class));
        String name = me.path("fullName").asText("");
        if (name.isBlank()) name = me.path("username").asText("");
        return new Connection(token, name.isBlank() ? null : name);
    }

    @Override
    public List<Target> targets(String token) {
        JsonNode boards = ProviderCalls.run(SERVICE, () -> http.get()
                .uri("/1/members/me/boards?filter=open&fields=name&lists=open&list_fields=name")
                .header("Authorization", auth(token)).retrieve().body(JsonNode.class));
        List<Target> out = new ArrayList<>();
        for (JsonNode board : boards) {
            for (JsonNode list : board.path("lists")) {
                out.add(new Target(list.path("id").asText(), list.path("name").asText(), board.path("name").asText()));
            }
        }
        return out;
    }

    @Override
    public Result export(String token, String listId, Payload p) {
        if (p.content() == TaskExporter.Content.TAREFAS) {
            int created = 0;
            String first = null;
            for (TaskItem t : p.tasks().stream().limit(MAX_TASKS).toList()) {
                Map<String, Object> card = new HashMap<>();
                card.put("idList", listId);
                card.put("name", cut(t.text(), 500));
                card.put("desc", taskDescription(t, p));
                if (t.due() != null) card.put("due", t.due() + "T12:00:00.000Z");
                JsonNode created1 = post(token, card);
                if (first == null) first = created1.path("shortUrl").asText(null);
                created++;
            }
            return new Result(created, first);
        }
        Map<String, Object> card = new HashMap<>();
        card.put("idList", listId);
        card.put("name", cut(p.meetingTitle(), 500));
        card.put("desc", summaryDescription(p));
        return new Result(1, post(token, card).path("shortUrl").asText(null));
    }

    private JsonNode post(String token, Map<String, Object> card) {
        return ProviderCalls.run(SERVICE, () -> http.post().uri("/1/cards")
                .header("Authorization", auth(token))
                .contentType(MediaType.APPLICATION_JSON).body(card).retrieve().body(JsonNode.class));
    }

    private String auth(String token) {
        return "OAuth oauth_consumer_key=\"" + apiKey + "\", oauth_token=\"" + token + "\"";
    }

    static String taskDescription(TaskItem t, Payload p) {
        StringBuilder sb = new StringBuilder();
        if (t.owner() != null && !t.owner().isBlank()) sb.append("Responsável: ").append(t.owner()).append("\n\n");
        sb.append("Reunião: ").append(p.meetingTitle());
        if (p.meetingUrl() != null) sb.append("\n").append(p.meetingUrl());
        return cut(sb.toString(), MAX_DESC);
    }

    static String summaryDescription(Payload p) {
        StringBuilder sb = new StringBuilder();
        sb.append(p.summaryMd() == null ? "" : p.summaryMd().strip());
        if (!p.decisions().isEmpty()) {
            sb.append("\n\n**Decisões**\n");
            p.decisions().forEach(d -> sb.append("- ").append(d).append("\n"));
        }
        if (!p.tasks().isEmpty()) {
            sb.append("\n**Tarefas**\n");
            for (TaskItem t : p.tasks()) {
                sb.append("- ").append(t.text());
                if (t.owner() != null && !t.owner().isBlank()) sb.append(" (").append(t.owner()).append(")");
                if (t.due() != null) sb.append(" até ").append(t.due());
                sb.append("\n");
            }
        }
        if (p.meetingUrl() != null) sb.append("\nReunião no Ouvira: ").append(p.meetingUrl());
        return cut(sb.toString(), MAX_DESC);
    }
}
