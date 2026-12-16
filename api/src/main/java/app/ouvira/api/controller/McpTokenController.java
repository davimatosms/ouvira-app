package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.McpInfoResponse;
import app.ouvira.api.dto.McpTokenRequest;
import app.ouvira.api.dto.McpTokenResponse;
import app.ouvira.api.service.PublicIds;
import app.ouvira.api.service.McpTokenService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Conta: URL do servidor MCP e tokens pessoais (criar mostra o token uma vez; revogar). */
@RestController
public class McpTokenController {

    private final McpTokenService tokens;
    private final PublicIds ids;

    public McpTokenController(McpTokenService tokens, PublicIds ids) {
        this.ids = ids;
        this.tokens = tokens;
    }

    @GetMapping("/api/mcp")
    public McpInfoResponse info(@AuthenticationPrincipal AuthUser user) {
        return tokens.info(user.id());
    }

    @PostMapping("/api/mcp/tokens")
    @ResponseStatus(HttpStatus.CREATED)
    public McpTokenResponse create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody McpTokenRequest request) {
        return tokens.create(user.id(), request.name());
    }

    @DeleteMapping("/api/mcp/tokens/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.mcpToken(rawId);
        tokens.revoke(user.id(), id);
    }
}
