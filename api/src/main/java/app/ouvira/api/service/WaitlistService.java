package app.ouvira.api.service;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.WaitlistEntry;
import app.ouvira.api.repository.WaitlistRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class WaitlistService {

    private static final Logger log = LoggerFactory.getLogger(WaitlistService.class);

    public enum JoinResult { CREATED, ALREADY_EXISTS }

    private static final SecureRandom RANDOM = new SecureRandom();

    /** Página do front que confirma a vaga (web/app/lista-de-espera/confirmar). */
    static final String CONFIRM_PAGE = "/lista-de-espera/confirmar/?token=";

    private final WaitlistRepository repository;
    private final EmailSender emailSender;
    private final String appUrl;

    public WaitlistService(WaitlistRepository repository, EmailSender emailSender,
                           @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.repository = repository;
        this.emailSender = emailSender;
        this.appUrl = appUrl.replaceAll("/+$", "");
    }

    /** Idempotente: e-mail repetido não duplica, não reenvia e não revela nada. */
    public JoinResult join(String rawEmail, String source) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (repository.findByEmail(email).isPresent()) {
            return JoinResult.ALREADY_EXISTS;
        }
        String token = newToken();
        try {
            repository.saveAndFlush(new WaitlistEntry(email, token, sanitizeSource(source)));
        } catch (DataIntegrityViolationException e) {
            return JoinResult.ALREADY_EXISTS; // corrida entre duas requisições
        }
        try {
            emailSender.sendWaitlistConfirmation(email, confirmPageUrl(token));
        } catch (RuntimeException e) {
            // O e-mail já está salvo: falha no envio (cota do SMTP, rede) não pode virar erro na landing.
            log.warn("Lista de espera: e-mail salvo, mas a confirmação não foi enviada ({})", e.getClass().getSimpleName());
        }
        return JoinResult.CREATED;
    }

    /** Link do e-mail: a página do front, que chama {@code GET /api/waitlist/confirm} e mostra o resultado. */
    public String confirmPageUrl(String token) {
        return appUrl + CONFIRM_PAGE + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    public void confirm(String token) {
        WaitlistEntry entry = repository.findByConfirmToken(token)
                .orElseThrow(() -> new NotFoundException("Link de confirmação inválido ou expirado."));
        if (!entry.isConfirmed()) {
            entry.confirm();
            repository.save(entry);
        }
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Origem do cadastro: minúsculas, só [a-z0-9._-], até 40 caracteres; vazia vira null. */
    static String sanitizeSource(String s) {
        if (s == null) return null;
        String clean = s.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "");
        if (clean.length() > 40) clean = clean.substring(0, 40);
        return clean.isEmpty() ? null : clean;
    }
}
