package app.ouvira.api.controller;

import app.ouvira.api.dto.BotInternalDtos;
import app.ouvira.api.exception.IntegrationUnavailableException;
import app.ouvira.api.exception.UnauthorizedException;
import app.ouvira.api.service.BotService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Rotas do serviço {@code bot/} (não são do navegador). Sem login: a chamada leva o segredo compartilhado
 * {@code BOT_API_TOKEN} no header {@code X-Bot-Token}. Sem o segredo configurado, tudo responde 503.
 */
@RestController
@RequestMapping("/api/internal/bot")
public class BotInternalController {

    private final BotService bots;
    private final byte[] token;

    public BotInternalController(BotService bots, @Value("${ouvira.bot.api-token:}") String token) {
        this.bots = bots;
        this.token = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
    }

    /** Próxima sessão para o robô entrar; 204 quando não há nenhuma (ou o limite de robôs está cheio). */
    @PostMapping("/claim")
    public ResponseEntity<BotInternalDtos.Claim> claim(@RequestHeader(value = "X-Bot-Token", required = false) String given) {
        authorize(given);
        return bots.claim().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/sessions/{id}/status")
    public BotInternalDtos.Ack status(@RequestHeader(value = "X-Bot-Token", required = false) String given, @PathVariable long id,
                                      @Valid @RequestBody BotInternalDtos.StatusReport report) {
        authorize(given);
        return bots.report(id, report.status(), report.detail());
    }

    @PostMapping(path = "/sessions/{id}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BotInternalDtos.AudioReceipt audio(@RequestHeader(value = "X-Bot-Token", required = false) String given,
                                              @PathVariable long id, @RequestParam("file") MultipartFile file) {
        authorize(given);
        return bots.receiveAudio(id, file);
    }

    /** Quem o robô viu na reunião, no fim da gravação (#317). Substitui a lista anterior da sessão. */
    @PostMapping("/sessions/{id}/participants")
    public ResponseEntity<Void> participants(@RequestHeader(value = "X-Bot-Token", required = false) String given,
                                             @PathVariable long id, @Valid @RequestBody BotInternalDtos.Participants body) {
        authorize(given);
        bots.reportParticipants(id, body.names());
        return ResponseEntity.noContent().build();
    }

    /** Quem o Meet mostrou falando durante a gravação (#443). Chega antes do áudio; substitui a lista anterior. */
    @PostMapping("/sessions/{id}/speakers")
    public ResponseEntity<Void> speakers(@RequestHeader(value = "X-Bot-Token", required = false) String given,
                                         @PathVariable long id, @Valid @RequestBody BotInternalDtos.Speakers body) {
        authorize(given);
        bots.reportSpeakers(id, body.turns());
        return ResponseEntity.noContent().build();
    }

    /** Alguém pediu para o robô sair: apaga tudo desta reunião. */
    @PostMapping("/sessions/{id}/opt-out")
    public ResponseEntity<Void> optOut(@RequestHeader(value = "X-Bot-Token", required = false) String given, @PathVariable long id) {
        authorize(given);
        bots.optOut(id);
        return ResponseEntity.noContent().build();
    }

    private void authorize(String given) {
        if (token.length == 0) throw new IntegrationUnavailableException("O robô de reunião não está configurado neste servidor.");
        if (given == null || !MessageDigest.isEqual(token, given.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("Token do robô inválido.");
        }
    }
}
