package app.ouvira.api.provider;

import static app.ouvira.api.provider.ProviderCalls.cut;
import static app.ouvira.api.provider.ProviderCalls.enc;

import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import app.ouvira.api.model.IntegrationType;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Notion (integração pública, OAuth): cria páginas numa database, uma por tarefa, ou uma página com o resumo. */
@Component
public class NotionExporter implements TaskExporter {

    static final String BASE = "https://api.notion.com";
    static final String VERSION = "2022-06-28";
    static final int MAX_TASKS = 50;
    static final int MAX_BLOCKS = 100;
    static final int MAX_TEXT = 2000;
    private static final String SERVICE = "Notion";

    private final RestClient http;
    private final String clientId;
    private final String clientSecret;

    @Autowired
    public NotionExporter(RestClient.Builder builder,
                          @Value("${ouvira.integrations.notion.client-id:}") String clientId,
                          @Value("${ouvira.integrations.notion.client-secret:}") String clientSecret) {
        this(ProviderCalls.withTimeout(builder), clientId, clientSecret, BASE);
    }

    NotionExporter(RestClient.Builder builder, String clientId, String clientSecret, String baseUrl) {
        this.http = builder.baseUrl(baseUrl).defaultHeader("Notion-Version", VERSION).build();
        this.clientId = clientId == null ? "" : clientId;
        this.clientSecret = clientSecret == null ? "" : clientSecret;
    }

    @Override
    public IntegrationType type() { return IntegrationType.NOTION; }

    @Override
    public boolean available() { return !clientId.isBlank() && !clientSecret.isBlank(); }

    @Override
    public String authorizationUrl(String state, String callbackUrl, String appReturnUrl) {
        return BASE + "/v1/oauth/authorize?client_id=" + enc(clientId) + "&response_type=code&owner=user"
                + "&redirect_uri=" + enc(callbackUrl) + "&state=" + enc(state);
    }

    @Override
    public Connection connect(String code, String callbackUrl) {
        String basic = Base64.getEncoder().encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        JsonNode body = ProviderCalls.run(SERVICE, () -> http.post().uri("/v1/oauth/token")
                .header("Authorization", "Basic " + basic)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("grant_type", "authorization_code", "code", code, "redirect_uri", callbackUrl))
                .retrieve().body(JsonNode.class));
        String token = text(body, "access_token");
        if (token.isBlank()) throw new IntegrationProviderException(Kind.FAILED, "O Notion não devolveu o acesso. Tente conectar de novo.");
        return new Connection(token, text(body, "workspace_name"));
    }

    @Override
    public List<Target> targets(String token) {
        JsonNode body = ProviderCalls.run(SERVICE, () -> http.post().uri("/v1/search")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("filter", Map.of("property", "object", "value", "database"), "page_size", 100))
                .retrieve().body(JsonNode.class));
        List<Target> out = new ArrayList<>();
        for (JsonNode db : body.path("results")) {
            out.add(new Target(db.path("id").asText(), plain(db.path("title"), "Database sem nome"), null));
        }
        return out;
    }

    @Override
    public Result export(String token, String databaseId, Payload p) {
        String titleProp = titleProperty(token, databaseId);
        if (p.content() == TaskExporter.Content.TAREFAS) {
            int created = 0;
            String first = null;
            for (TaskItem t : p.tasks().stream().limit(MAX_TASKS).toList()) {
                JsonNode page = createPage(token, databaseId, titleProp, cut(t.text(), MAX_TEXT), taskBlocks(t, p));
                if (first == null) first = page.path("url").asText(null);
                created++;
            }
            return new Result(created, first);
        }
        JsonNode page = createPage(token, databaseId, titleProp, cut(p.meetingTitle(), MAX_TEXT), summaryBlocks(p));
        return new Result(1, page.path("url").asText(null));
    }

    private String titleProperty(String token, String databaseId) {
        JsonNode db = ProviderCalls.run(SERVICE, () -> http.get().uri("/v1/databases/{id}", databaseId)
                .header("Authorization", "Bearer " + token).retrieve().body(JsonNode.class));
        for (var it = db.path("properties").fields(); it.hasNext(); ) {
            var e = it.next();
            if ("title".equals(e.getValue().path("type").asText())) return e.getKey();
        }
        throw new IntegrationProviderException(Kind.BAD_TARGET, "Não achei a coluna de título nessa database do Notion.");
    }

    private JsonNode createPage(String token, String databaseId, String titleProp, String title, List<Map<String, Object>> blocks) {
        Map<String, Object> body = Map.of(
                "parent", Map.of("database_id", databaseId),
                "properties", Map.of(titleProp, Map.of("title", List.of(Map.of("text", Map.of("content", title))))),
                "children", blocks);
        return ProviderCalls.run(SERVICE, () -> http.post().uri("/v1/pages")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(JsonNode.class));
    }

    static List<Map<String, Object>> taskBlocks(TaskItem t, Payload p) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        if (t.owner() != null && !t.owner().isBlank()) blocks.add(block("paragraph", "Responsável: " + t.owner()));
        if (t.due() != null) blocks.add(block("paragraph", "Prazo: " + t.due()));
        blocks.add(link("Reunião: " + p.meetingTitle(), p.meetingUrl()));
        return blocks;
    }

    static List<Map<String, Object>> summaryBlocks(Payload p) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        blocks.add(link("Abrir a reunião no Ouvira", p.meetingUrl()));
        blocks.add(block("heading_2", "Resumo"));
        for (String line : (p.summaryMd() == null ? "" : p.summaryMd()).split("\\R")) {
            String l = line.strip();
            if (l.isEmpty()) continue;
            if (l.startsWith("#")) blocks.add(block("heading_3", l.replaceFirst("^#+\\s*", "")));
            else if (l.startsWith("- ") || l.startsWith("* ")) blocks.add(block("bulleted_list_item", l.substring(2)));
            else blocks.add(block("paragraph", l));
        }
        if (!p.decisions().isEmpty()) {
            blocks.add(block("heading_2", "Decisões"));
            p.decisions().forEach(d -> blocks.add(block("bulleted_list_item", d)));
        }
        if (!p.tasks().isEmpty()) {
            blocks.add(block("heading_2", "Tarefas"));
            for (TaskItem t : p.tasks()) {
                String extra = (t.owner() == null || t.owner().isBlank() ? "" : " (" + t.owner() + ")")
                        + (t.due() == null ? "" : " até " + t.due());
                blocks.add(block("to_do", t.text() + extra));
            }
        }
        return blocks.size() > MAX_BLOCKS ? new ArrayList<>(blocks.subList(0, MAX_BLOCKS)) : blocks;
    }

    private static Map<String, Object> block(String type, String text) {
        Map<String, Object> content = new java.util.HashMap<>();
        content.put("rich_text", List.of(Map.of("type", "text", "text", Map.of("content", cut(text, MAX_TEXT)))));
        if ("to_do".equals(type)) content.put("checked", false);
        return Map.of("object", "block", "type", type, type, content);
    }

    private static Map<String, Object> link(String text, String url) {
        Map<String, Object> t = new java.util.HashMap<>();
        t.put("content", cut(text, MAX_TEXT));
        if (url != null && !url.isBlank()) t.put("link", Map.of("url", url));
        return Map.of("object", "block", "type", "paragraph",
                "paragraph", Map.of("rich_text", List.of(Map.of("type", "text", "text", t))));
    }

    private static String plain(JsonNode richText, String fallback) {
        StringBuilder sb = new StringBuilder();
        for (JsonNode n : richText) sb.append(n.path("plain_text").asText(""));
        return sb.isEmpty() ? fallback : sb.toString();
    }

    private static String text(JsonNode node, String field) {
        return node == null ? "" : node.path(field).asText("");
    }
}
