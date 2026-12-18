package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.BotJoinRequest;
import app.ouvira.api.dto.BotSessionResponse;
import app.ouvira.api.dto.BotSettingsRequest;
import app.ouvira.api.dto.BotSettingsResponse;
import app.ouvira.api.service.PublicIds;
import app.ouvira.api.service.BotService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Robô de reunião: regras de entrada, "Enviar robô agora" e o andamento de cada sessão. */
@RestController
public class BotController {

    private final BotService bots;
    private final PublicIds ids;

    public BotController(BotService bots, PublicIds ids) {
        this.ids = ids;
        this.bots = bots;
    }

    @GetMapping("/api/bot/settings")
    public BotSettingsResponse settings(@AuthenticationPrincipal AuthUser user) {
        return bots.settings(user.id());
    }

    @PutMapping("/api/bot/settings")
    public BotSettingsResponse updateSettings(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody BotSettingsRequest request) {
        return bots.updateSettings(user.id(), request);
    }

    @PostMapping("/api/bot/join")
    @ResponseStatus(HttpStatus.CREATED)
    public BotSessionResponse join(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody BotJoinRequest request) {
        return bots.join(user.id(), request.meetingUrl(), request.participantEmails());
    }

    @GetMapping("/api/bot/sessions")
    public List<BotSessionResponse> sessions(@AuthenticationPrincipal AuthUser user) {
        return bots.recent(user.id());
    }

    @GetMapping("/api/bot/sessions/{id}")
    public BotSessionResponse session(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.botSession(rawId);
        return bots.get(user.id(), id);
    }

    /** Tira o robô da reunião (antes ou durante). */
    @DeleteMapping("/api/bot/sessions/{id}")
    public BotSessionResponse cancel(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.botSession(rawId);
        return bots.cancel(user.id(), id);
    }
}
