package app.ouvira.api.controller;

import app.ouvira.api.service.PublicIds;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.ConnectUrlResponse;
import app.ouvira.api.dto.ExportRequest;
import app.ouvira.api.dto.ExportResponse;
import app.ouvira.api.dto.IntegrationResponse;
import app.ouvira.api.dto.IntegrationTargetResponse;
import app.ouvira.api.dto.MeetingExportResponse;
import app.ouvira.api.dto.TrelloTokenRequest;
import app.ouvira.api.service.IntegrationService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Integrações (Notion, Trello, Slack): conectar, listar destinos e enviar tarefas ou resumo de uma reunião. */
@RestController
public class IntegrationController {

    private final PublicIds ids;

    private final IntegrationService integrations;

    public IntegrationController(IntegrationService integrations, PublicIds ids) {
        this.ids = ids;
        this.integrations = integrations;
    }

    @GetMapping("/api/integrations")
    public List<IntegrationResponse> list(@AuthenticationPrincipal AuthUser user) {
        return integrations.list(user.id());
    }

    @GetMapping("/api/integrations/{tipo}/connect")
    public ConnectUrlResponse connect(@AuthenticationPrincipal AuthUser user, @PathVariable String tipo) {
        return integrations.connectUrl(user.id(), tipo);
    }

    /**
     * Callback do OAuth (Notion e Slack). Público: quem chama é o navegador, vindo do serviço, sem JWT;
     * o usuário vem do {@code state} assinado. Redireciona para o front com {@code status=ok|erro|negado}.
     */
    @GetMapping("/api/integrations/{tipo}/callback")
    public ResponseEntity<Void> callback(@PathVariable String tipo,
                                         @RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error) {
        String target = integrations.handleCallback(tipo, code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, URI.create(target).toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    /** Trello: o front lê o token do fragmento da URL de retorno e o envia aqui. */
    @PostMapping("/api/integrations/{tipo}/token")
    public IntegrationResponse token(@AuthenticationPrincipal AuthUser user, @PathVariable String tipo,
                                     @Valid @RequestBody TrelloTokenRequest request) {
        return integrations.connectWithToken(user.id(), tipo, request.token());
    }

    @DeleteMapping("/api/integrations/{tipo}")
    public ResponseEntity<Void> disconnect(@AuthenticationPrincipal AuthUser user, @PathVariable String tipo) {
        integrations.disconnect(user.id(), tipo);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/integrations/{tipo}/targets")
    public List<IntegrationTargetResponse> targets(@AuthenticationPrincipal AuthUser user, @PathVariable String tipo) {
        return integrations.targets(user.id(), tipo);
    }

    @PostMapping("/api/meetings/{id}/export")
    public ExportResponse export(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                 @Valid @RequestBody ExportRequest request) {
        long id = ids.meeting(rawId);
        return integrations.export(user.id(), id, request);
    }

    @GetMapping("/api/meetings/{id}/exports")
    public List<MeetingExportResponse> exports(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return integrations.exports(user.id(), id);
    }
}
