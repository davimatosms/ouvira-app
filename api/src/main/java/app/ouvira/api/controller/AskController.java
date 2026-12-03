package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.AskRequest;
import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.service.AskService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Perguntar (v0.2): pergunta sobre as reuniões de quem está logado, com citações. */
@RestController
public class AskController {

    private final AskService asks;

    public AskController(AskService asks) {
        this.asks = asks;
    }

    @PostMapping("/api/ask")
    public AskResponse ask(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AskRequest request) {
        return asks.ask(user.id(), request.question());
    }
}
