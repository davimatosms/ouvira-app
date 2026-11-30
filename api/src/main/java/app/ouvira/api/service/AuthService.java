package app.ouvira.api.service;

import app.ouvira.api.dto.AuthResponse;
import app.ouvira.api.dto.UserResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.UnauthorizedException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.provider.CaptchaVerifier;
import app.ouvira.api.provider.GoogleIdentity;
import app.ouvira.api.provider.GoogleTokenVerifier;
import app.ouvira.api.repository.AppUserRepository;
import java.time.Clock;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final GoogleTokenVerifier google;
    private final CaptchaVerifier captcha;
    private final LoginCodeService codes;
    private final JwtService jwt;
    private final Clock clock;

    public AuthService(AppUserRepository users, GoogleTokenVerifier google, CaptchaVerifier captcha,
                       LoginCodeService codes, JwtService jwt, Clock clock) {
        this.users = users;
        this.google = google;
        this.captcha = captcha;
        this.codes = codes;
        this.jwt = jwt;
        this.clock = clock;
    }

    @Transactional
    public AuthResponse loginWithGoogle(String idToken) {
        GoogleIdentity id;
        try {
            id = google.verify(idToken);
        } catch (IllegalArgumentException e) {
            throw new UnauthorizedException("Não foi possível entrar com o Google. Tente de novo.");
        }
        if (id.sub() == null || id.email() == null || !id.emailVerified()) {
            throw new UnauthorizedException("Seu e-mail do Google não está verificado.");
        }
        String email = normalize(id.email());
        AppUser user = users.findByGoogleSub(id.sub())
                .or(() -> users.findByEmail(email))
                .orElseGet(() -> new AppUser(email));
        if (user.getGoogleSub() == null) user.setGoogleSub(id.sub());
        if (user.getName() == null && id.name() != null && !id.name().isBlank()) user.setName(id.name());
        if (user.getAvatarUrl() == null) user.setAvatarUrl(id.picture());
        return finish(user);
    }

    public void startEmail(String rawEmail, String turnstileToken) {
        if (!captcha.verify(turnstileToken)) {
            throw new BadRequestException("Não conseguimos confirmar que você é uma pessoa. Tente de novo.");
        }
        codes.start(normalize(rawEmail));
    }

    @Transactional
    public AuthResponse verifyEmail(String rawEmail, String code) {
        String email = normalize(rawEmail);
        if (!codes.verify(email, code)) {
            throw new BadRequestException("Código inválido ou expirado.");
        }
        return finish(users.findByEmail(email).orElseGet(() -> new AppUser(email)));
    }

    private AuthResponse finish(AppUser user) {
        user.setLastLoginAt(clock.instant());
        AppUser saved = users.save(user);
        return new AuthResponse(jwt.issue(saved), UserResponse.of(saved));
    }

    static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
