package app.ouvira.api.controller;

import app.ouvira.api.dto.PreferencesRequest;
import app.ouvira.api.service.UnsubscribeTokens;
import app.ouvira.api.service.UserService;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Descadastro do resumo da semana, sem login, pelo link do e-mail. Responde uma página HTML mínima
 * (quem clica no e-mail precisa ver o resultado). Só mexe em {@code weeklyEmail} do dono do token.
 */
@RestController
public class UnsubscribeController {

    private final UnsubscribeTokens tokens;
    private final UserService users;

    public UnsubscribeController(UnsubscribeTokens tokens, UserService users) {
        this.tokens = tokens;
        this.users = users;
    }

    @GetMapping(value = "/api/public/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribe(@RequestParam(required = false) String token) {
        Optional<Long> userId = tokens.verify(token);
        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(page("Link inválido",
                    "Este link de descadastro não é válido. Você pode desligar o resumo da semana nas preferências da sua conta."));
        }
        try {
            users.updatePreferences(userId.get(), new PreferencesRequest(null, null, false));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(page("Conta não encontrada",
                    "Não encontramos esta conta, então não há nada a descadastrar."));
        }
        return ResponseEntity.ok(page("Pronto, descadastrado",
                "Você não receberá mais o resumo da semana. As outras preferências continuam como estavam."));
    }

    private static String page(String title, String text) {
        return "<!doctype html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>" + title + " - Ouvira</title></head>"
                + "<body style=\"margin:0;background:#F4F7FB;color:#0E1A2B;font-family:Inter,Helvetica,Arial,sans-serif;\">"
                + "<main style=\"max-width:480px;margin:15vh auto;padding:0 20px;\">"
                + "<h1 style=\"font-size:28px;margin:0 0 12px 0;\">" + title + "</h1>"
                + "<p style=\"font-size:16px;line-height:1.55;color:#4A5A70;\">" + text + "</p></main></body></html>";
    }
}
