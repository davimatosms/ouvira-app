package app.ouvira.api.service;

import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.provider.CaptchaVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Turnstile na lista de espera (#157). Desligado por padrão: a lista é o único cadastro que precisa
 * seguir funcionando, então só passa a exigir o token quando {@code WAITLIST_CAPTCHA=true}
 * (e o {@code TURNSTILE_SECRET} e a chave do site estiverem configurados). O rate limit por IP vale sempre.
 */
@Service
public class WaitlistCaptcha {

    private final CaptchaVerifier captcha;
    private final boolean required;

    public WaitlistCaptcha(CaptchaVerifier captcha,
                           @Value("${ouvira.waitlist.captcha-required:false}") boolean required) {
        this.captcha = captcha;
        this.required = required;
    }

    public void check(String token) {
        if (required && !captcha.verify(token)) {
            throw new BadRequestException("Não conseguimos confirmar que você é uma pessoa. Tente de novo.");
        }
    }
}
