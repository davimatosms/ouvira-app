package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.AskHistoryResponse;
import app.ouvira.api.dto.AskRequest;
import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.service.AskHistoryService;
import app.ouvira.api.service.AskService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Perguntar (v0.2): pergunta sobre as reuniões de quem está logado, com citações. */
@RestController
public class AskController {

    private final AskService asks;
    private final AskHistoryService history;

    public AskController(AskService asks, AskHistoryService history) {
        this.asks = asks;
        this.history = history;
    }

    @PostMapping("/api/ask")
    public AskResponse ask(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AskRequest request) {
        return asks.ask(user.id(), request.question());
    }

    /** As perguntas recentes de quem está logado, mais nova primeiro (padrão 20, máximo 50). */
    @GetMapping("/api/ask/history")
    public List<AskHistoryResponse> history(@AuthenticationPrincipal AuthUser user, @RequestParam(required = false) Integer limit) {
        return history.list(user.id(), limit);
    }

    @DeleteMapping("/api/ask/history/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        history.delete(user.id(), rawId);
    }
}
