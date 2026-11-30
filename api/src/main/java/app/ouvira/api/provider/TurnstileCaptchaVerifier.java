package app.ouvira.api.provider;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/** Sem segredo configurado (dev), aceita qualquer valor. */
@Component
public class TurnstileCaptchaVerifier implements CaptchaVerifier {

    private static final Logger log = LoggerFactory.getLogger(TurnstileCaptchaVerifier.class);
    private static final String SITEVERIFY = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    private final String secret;
    private final RestClient http = RestClient.create();

    public TurnstileCaptchaVerifier(@Value("${ouvira.auth.turnstile-secret:}") String secret) {
        this.secret = secret;
    }

    @Override
    public boolean verify(String token) {
        if (secret == null || secret.isBlank()) {
            return true;
        }
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("secret", secret);
            form.add("response", token);
            Map<?, ?> body = http.post().uri(SITEVERIFY)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(Map.class);
            return body != null && Boolean.TRUE.equals(body.get("success"));
        } catch (Exception e) {
            log.warn("Falha ao consultar o Turnstile: {}", e.getMessage());
            return false;
        }
    }
}
