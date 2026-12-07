package app.ouvira.api.controller;

import app.ouvira.api.dto.ErrorResponse;
import app.ouvira.api.service.McpServer;
import app.ouvira.api.service.McpTokenService;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Servidor MCP remoto (Streamable HTTP) em {@code /mcp}. Autenticação própria por token pessoal
 * ({@code Authorization: Bearer ouv_...}); a rota fica fora do JWT do app (ver SecurityConfig).
 */
@RestController
public class McpController {

    private final McpServer server;
    private final McpTokenService tokens;

    public McpController(McpServer server, McpTokenService tokens) {
        this.server = server;
        this.tokens = tokens;
    }

    @PostMapping(value = "/mcp", consumes = MediaType.ALL_VALUE)
    public ResponseEntity<?> post(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                  @RequestBody String body) {
        Optional<Long> user = tokens.authenticate(bearer(authorization));
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"ouvira\"")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(ErrorResponse.of("Token inválido ou revogado. Crie outro em Conta > Conectar ao Claude / ChatGPT."));
        }
        Optional<JsonNode> response = server.handle(user.get(), body);
        if (response.isEmpty()) return ResponseEntity.accepted().build();
        boolean parseError = response.get().path("error").path("code").asInt(0) == McpServer.PARSE_ERROR;
        return ResponseEntity.status(parseError ? HttpStatus.BAD_REQUEST : HttpStatus.OK)
                .contentType(MediaType.APPLICATION_JSON).body(response.get());
    }

    /** Sem fluxo SSE do servidor para o cliente: o transporte permite responder 405. */
    @GetMapping("/mcp")
    public ResponseEntity<Void> get() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header(HttpHeaders.ALLOW, "POST").build();
    }

    /** Sem sessões, não há o que encerrar. */
    @DeleteMapping("/mcp")
    public ResponseEntity<Void> delete() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header(HttpHeaders.ALLOW, "POST").build();
    }

    public static String bearer(String header) {
        if (header == null || header.length() < 8 || !header.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
        return header.substring(7).trim();
    }
}
