package app.ouvira.api.service;

import app.ouvira.api.model.EmailSuppression;
import app.ouvira.api.repository.EmailSuppressionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lista de quem não quer mais receber a transcrição das reuniões em que participou (#317).
 * Guarda só o SHA-256 do e-mail normalizado. Monta também o link de descadastro de cada e-mail.
 */
@Service
public class EmailSuppressionService {

    private final EmailSuppressionRepository repo;
    private final ParticipantEmailTokens tokens;
    private final String apiUrl;

    public EmailSuppressionService(EmailSuppressionRepository repo, ParticipantEmailTokens tokens,
                                   @Value("${ouvira.integrations.public-api-url:http://localhost:8080}") String apiUrl) {
        this.repo = repo;
        this.tokens = tokens;
        this.apiUrl = apiUrl.replaceAll("/+$", "");
    }

    public boolean isSuppressed(String email) {
        String e = ParticipantEmailTokens.normalize(email);
        return e.isEmpty() || repo.existsById(hash(e));
    }

    @Transactional
    public void suppress(String email) {
        String h = hash(ParticipantEmailTokens.normalize(email));
        if (!repo.existsById(h)) repo.save(new EmailSuppression(h));
    }

    /** Link público que descadastra este e-mail com um clique. */
    public String unsubscribeUrl(String email) {
        return apiUrl + "/api/public/descadastro?token=" + tokens.issue(email);
    }

    static String hash(String normalizedEmail) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(normalizedEmail.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
