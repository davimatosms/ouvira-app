package app.ouvira.api.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Servidor MCP (Model Context Protocol) no transporte Streamable HTTP, sem sessão e sem SSE: cada POST traz uma
 * mensagem JSON-RPC 2.0 e a resposta volta como {@code application/json}. Implementa o subconjunto necessário
 * para ferramentas: {@code initialize}, {@code notifications/*}, {@code ping}, {@code tools/list} e {@code tools/call}.
 * (Escolha: o SDK Java oficial traria um servlet/transporte próprio e mais dependências para quatro métodos.)
 */
@Service
public class McpServer {

    private static final Logger log = LoggerFactory.getLogger(McpServer.class);

    static final String LATEST = "2025-06-18";
    static final List<String> SUPPORTED = List.of("2025-06-18", "2025-03-26", "2024-11-05");
    static final String INSTRUCTIONS = "Ouvira guarda reuniões transcritas em português do Brasil, com resumo, decisões e tarefas. "
            + "Use listar_reunioes para achar a reunião, obter_reuniao para ler o resumo e buscar_transcricao para achar falas. "
            + "perguntar responde com citações, mas gasta a cota de IA: use só quando as outras não bastarem.";

    public static final int PARSE_ERROR = -32700;
    public static final int INVALID_REQUEST = -32600;
    public static final int METHOD_NOT_FOUND = -32601;
    public static final int INVALID_PARAMS = -32602;
    public static final int INTERNAL_ERROR = -32603;

    private final McpTools tools;
    private final ObjectMapper mapper;

    public McpServer(McpTools tools, ObjectMapper mapper) {
        this.tools = tools;
        this.mapper = mapper;
    }

    /** Resposta pronta para o corpo HTTP, ou vazio quando só havia notificações (HTTP 202 sem corpo). */
    public Optional<JsonNode> handle(long userId, String body) {
        JsonNode root;
        try {
            root = mapper.readTree(body);
        } catch (JsonProcessingException | IllegalArgumentException e) {
            return Optional.of(error(null, PARSE_ERROR, "JSON inválido."));
        }
        if (root == null || root.isMissingNode()) return Optional.of(error(null, PARSE_ERROR, "JSON inválido."));
        if (root.isArray()) {
            if (root.isEmpty()) return Optional.of(error(null, INVALID_REQUEST, "Lote vazio."));
            ArrayNode out = mapper.createArrayNode();
            for (JsonNode item : root) handleOne(userId, item).ifPresent(out::add);
            return out.isEmpty() ? Optional.empty() : Optional.of(out);
        }
        return handleOne(userId, root);
    }

    private Optional<JsonNode> handleOne(long userId, JsonNode msg) {
        if (!msg.isObject()) return Optional.of(error(null, INVALID_REQUEST, "Mensagem inválida."));
        JsonNode id = msg.get("id");
        boolean hasId = id != null && !id.isNull();
        JsonNode method = msg.get("method");
        if (method == null || !method.isTextual()) {
            // resposta de cliente (result/error) ou lixo: sem id não há a quem responder
            if (msg.has("result") || msg.has("error")) return Optional.empty();
            return Optional.of(error(hasId ? id : null, INVALID_REQUEST, "Falta o campo method."));
        }
        if (!hasId) return Optional.empty(); // notificação (ex.: notifications/initialized)

        try {
            JsonNode params = msg.get("params");
            return Optional.of(switch (method.asText()) {
                case "initialize" -> ok(id, initialize(params));
                case "ping" -> ok(id, mapper.createObjectNode());
                case "tools/list" -> ok(id, mapper.createObjectNode().set("tools", tools.definitions()));
                case "tools/call" -> ok(id, call(userId, params));
                default -> error(id, METHOD_NOT_FOUND, "Método não suportado: " + method.asText() + ".");
            });
        } catch (McpTools.InvalidParams e) {
            return Optional.of(error(id, INVALID_PARAMS, e.getMessage()));
        } catch (RuntimeException e) {
            log.error("Falha no MCP ({})", method.asText(), e);
            return Optional.of(error(id, INTERNAL_ERROR, "Erro interno."));
        }
    }

    private ObjectNode initialize(JsonNode params) {
        String asked = params != null && params.hasNonNull("protocolVersion") ? params.get("protocolVersion").asText() : null;
        ObjectNode r = mapper.createObjectNode();
        r.put("protocolVersion", asked != null && SUPPORTED.contains(asked) ? asked : LATEST);
        r.putObject("capabilities").putObject("tools").put("listChanged", false);
        ObjectNode info = r.putObject("serverInfo");
        info.put("name", "ouvira");
        info.put("title", "Ouvira");
        info.put("version", "0.1.0");
        r.put("instructions", INSTRUCTIONS);
        return r;
    }

    private ObjectNode call(long userId, JsonNode params) {
        if (params == null || !params.hasNonNull("name") || !params.get("name").isTextual()) {
            throw new McpTools.InvalidParams("Falta o nome da ferramenta.");
        }
        McpTools.Result result = tools.call(userId, params.get("name").asText(), params.get("arguments"));
        ObjectNode r = mapper.createObjectNode();
        ArrayNode content = r.putArray("content");
        content.addObject().put("type", "text").put("text", result.text());
        r.put("isError", result.error());
        return r;
    }

    private ObjectNode ok(JsonNode id, JsonNode result) {
        ObjectNode r = mapper.createObjectNode();
        r.put("jsonrpc", "2.0");
        r.set("id", id);
        r.set("result", result);
        return r;
    }

    public ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode r = mapper.createObjectNode();
        r.put("jsonrpc", "2.0");
        if (id == null) r.putNull("id");
        else r.set("id", id);
        ObjectNode e = r.putObject("error");
        e.put("code", code);
        e.put("message", message);
        return r;
    }
}
