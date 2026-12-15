package app.ouvira.api.controller;

import app.ouvira.api.service.PublicIds;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.PublicShareResponse;
import app.ouvira.api.dto.ShareLinkResponse;
import app.ouvira.api.dto.ShareRequest;
import app.ouvira.api.service.ShareService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Compartilhar (v0.2): rotas do dono em /api/meetings/{id}/share e a leitura pública por token. */
@RestController
public class ShareController {

    private final PublicIds ids;

    private final ShareService shares;

    public ShareController(ShareService shares, PublicIds ids) {
        this.ids = ids;
        this.shares = shares;
    }

    @GetMapping("/api/meetings/{id}/share")
    public ShareLinkResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return shares.get(user.id(), id);
    }

    @PostMapping("/api/meetings/{id}/share")
    public ResponseEntity<ShareLinkResponse> create(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                                    @Valid @RequestBody(required = false) ShareRequest request) {
        long id = ids.meeting(rawId);
        return ResponseEntity.status(HttpStatus.CREATED).body(shares.create(user.id(), id, request));
    }

    @DeleteMapping("/api/meetings/{id}/share")
    public ResponseEntity<Void> revoke(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        shares.revoke(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    /** Sem autenticação. Headers de cache e noindex vêm do {@code PublicRouteHeadersFilter}. */
    @GetMapping("/api/public/share/{token}")
    public PublicShareResponse open(@PathVariable String token) {
        return shares.open(token);
    }
}
