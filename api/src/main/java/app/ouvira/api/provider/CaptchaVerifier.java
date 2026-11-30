package app.ouvira.api.provider;

/** Verificação anti-robô (Cloudflare Turnstile). */
public interface CaptchaVerifier {
    boolean verify(String token);
}
