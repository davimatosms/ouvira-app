package app.ouvira.api.service;

import app.ouvira.api.exception.TooManyRequestsException;
import app.ouvira.api.model.LoginCode;
import app.ouvira.api.repository.LoginCodeRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Códigos de 6 dígitos por e-mail: guardados só como HMAC-SHA256, 10 min, 5 tentativas, uso único. */
@Service
public class LoginCodeService {

    static final Duration VALIDITY = Duration.ofMinutes(10);
    static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);
    static final int MAX_PER_HOUR = 5;
    static final int MAX_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final LoginCodeRepository repository;
    private final EmailSender emailSender;
    private final Clock clock;
    private final byte[] pepper;

    @Autowired
    public LoginCodeService(LoginCodeRepository repository, EmailSender emailSender, Clock clock,
                            @Value("${ouvira.auth.code-pepper:}") String codePepper,
                            @Value("${ouvira.auth.jwt-secret}") String jwtSecret) {
        this.repository = repository;
        this.emailSender = emailSender;
        this.clock = clock;
        String p = codePepper == null || codePepper.isBlank() ? jwtSecret : codePepper;
        this.pepper = p.getBytes(StandardCharsets.UTF_8);
    }

    /** {@code email} já normalizado. */
    @Transactional
    public void start(String email) {
        Instant now = clock.instant();
        repository.deleteByEmailAndCreatedAtBefore(email, now.minus(Duration.ofHours(1)));
        Optional<LoginCode> last = repository.findTopByEmailOrderByCreatedAtDesc(email);
        if (last.isPresent() && now.isBefore(last.get().getCreatedAt().plus(RESEND_INTERVAL))) {
            throw new TooManyRequestsException("Aguarde 1 minuto para pedir um novo código.");
        }
        if (repository.countByEmailAndCreatedAtAfter(email, now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            throw new TooManyRequestsException("Você pediu muitos códigos. Tente de novo em 1 hora.");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        repository.save(new LoginCode(email, hash(email, code), now.plus(VALIDITY), now));
        emailSender.sendLoginCode(email, code);
    }

    /**
     * Sem {@code @Transactional} de propósito: a tentativa errada precisa ser gravada.
     * Devolve true só uma vez por código (o código é apagado ao acertar).
     */
    public boolean verify(String email, String code) {
        Optional<LoginCode> found = repository.findTopByEmailOrderByCreatedAtDesc(email);
        if (found.isEmpty() || code == null) {
            return false;
        }
        LoginCode stored = found.get();
        if (!clock.instant().isBefore(stored.getExpiresAt()) || stored.getAttempts() >= MAX_ATTEMPTS) {
            return false;
        }
        boolean ok = MessageDigest.isEqual(
                hash(email, code.trim()).getBytes(StandardCharsets.UTF_8),
                stored.getCodeHash().getBytes(StandardCharsets.UTF_8));
        if (ok) {
            repository.delete(stored);
        } else {
            stored.registerAttempt();
            repository.save(stored);
        }
        return ok;
    }

    private String hash(String email, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((email + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
