package app.ouvira.api.controller;

import app.ouvira.api.service.EmailSuppressionService;
import app.ouvira.api.service.ParticipantEmailTokens;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * Descadastro da transcrição para participantes (#317), sem login. O GET só mostra a página com o botão,
 * porque antivírus de e-mail abrem os links sozinhos e não podem descadastrar ninguém. O POST descadastra:
 * é o que o botão envia e também o clique único do cabeçalho List-Unsubscribe (RFC 8058) no Gmail e no Outlook.
 */
@RestController
public class ParticipantUnsubscribeController {

    private static final String PATH = "/api/public/descadastro";

    private final ParticipantEmailTokens tokens;
    private final EmailSuppressionService suppressions;

    public ParticipantUnsubscribeController(ParticipantEmailTokens tokens, EmailSuppressionService suppressions) {
        this.tokens = tokens;
        this.suppressions = suppressions;
    }

    @GetMapping(value = PATH, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> confirm(@RequestParam(required = false) String token) {
        Optional<String> email = tokens.verify(token);
        if (email.isEmpty()) return invalid();
        if (suppressions.isSuppressed(email.get())) return done();
        String form = "<form method=\"post\" action=\"" + PATH + "?token=" + HtmlUtils.htmlEscape(token) + "\">"
                + "<button type=\"submit\" style=\"border:0;border-radius:26px;background:#2459E8;color:#FFFFFF;"
                + "font:700 16px Inter,Helvetica,Arial,sans-serif;padding:14px 28px;cursor:pointer;\">Não quero mais receber</button></form>";
        return ResponseEntity.ok(page("Parar de receber transcrições",
                "O endereço " + HtmlUtils.htmlEscape(email.get()) + " deixa de receber a transcrição das reuniões gravadas com a Ouvira "
                        + "em que você participou.", form));
    }

    @PostMapping(value = PATH, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribe(@RequestParam(required = false) String token) {
        Optional<String> email = tokens.verify(token);
        if (email.isEmpty()) return invalid();
        suppressions.suppress(email.get());
        return done();
    }

    private static ResponseEntity<String> invalid() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(page("Link inválido",
                "Este link de descadastro não é válido. Abra o link do e-mail que você recebeu, sem cortar nenhuma parte.", ""));
    }

    private static ResponseEntity<String> done() {
        return ResponseEntity.ok(page("Pronto, descadastrado",
                "Você não vai mais receber a transcrição das reuniões em que participou.", ""));
    }

    static String page(String title, String text, String extra) {
        return "<!doctype html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><meta name=\"robots\" content=\"noindex\">"
                + "<title>" + title + " - Ouvira</title></head>"
                + "<body style=\"margin:0;background:#F4F7FB;color:#0E1A2B;font-family:Inter,Helvetica,Arial,sans-serif;\">"
                + "<main style=\"max-width:480px;margin:15vh auto;padding:0 20px;\">"
                + "<h1 style=\"font-size:28px;margin:0 0 12px 0;\">" + title + "</h1>"
                + "<p style=\"font-size:16px;line-height:1.55;color:#4A5A70;margin:0 0 24px 0;\">" + text + "</p>" + extra
                + "</main></body></html>";
    }
}
