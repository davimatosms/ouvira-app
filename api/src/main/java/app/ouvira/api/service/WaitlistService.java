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

    /** De onde veio a inscrição, como a landing mandou (o serviço limpa antes de salvar). */
    public record Origin(String source, String utmMedium, String utmCampaign, String referrer, String ref) {
        public Origin(String source, String utmMedium, String utmCampaign, String referrer) {
            this(source, utmMedium, utmCampaign, referrer, null);
        }

        public static Origin of(String source) {
            return new Origin(source, null, null, null, null);
        }
    }

    /** O que a página de confirmação mostra: o código de indicação, as indicações confirmadas e a posição na fila. */
    public record ConfirmStatus(String refCode, long referrals, Long position) {}

    /** Código de indicação: minúsculas e números, sem letras que se confundem (0/o, 1/l/i). */
    private static final String REF_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    static final int REF_LENGTH = 8;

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
        return join(rawEmail, Origin.of(source));
    }

    /** Idempotente: e-mail repetido não duplica, não reenvia, não muda a origem e não revela nada. */
    public JoinResult join(String rawEmail, Origin origin) {
        Origin o = origin == null ? Origin.of(null) : origin;
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (repository.findByEmail(email).isPresent()) {
            return JoinResult.ALREADY_EXISTS;
        }
        String token = newToken();
        WaitlistEntry entry = new WaitlistEntry(email, token, sanitizeSource(o.source()),
                sanitizeTag(o.utmMedium()), sanitizeTag(o.utmCampaign()), referrerHost(o.referrer()));
        entry.setRefCode(newRefCode());
        String ref = sanitizeRef(o.ref());
        if (ref != null) {
            // Indicação só conta para e-mail novo; quem indicou é outra inscrição (este e-mail ainda não existe).
            repository.findByRefCode(ref).ifPresent(r -> entry.setReferredBy(r.getId()));
        }
        try {
            repository.saveAndFlush(entry);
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

    /** Confirma o e-mail (de novo é só leitura) e devolve o link de indicação e a posição na fila. A vaga já valia desde a inscrição. */
    public ConfirmStatus confirm(String token) {
        WaitlistEntry entry = repository.findByConfirmToken(token)
                .orElseThrow(() -> new NotFoundException("Link de confirmação inválido ou expirado."));
        boolean changed = false;
        if (!entry.isConfirmed()) {
            entry.confirm();
            changed = true;
        }
        if (entry.getRefCode() == null) {
            entry.setRefCode(newRefCode());
            changed = true;
        }
        if (changed) {
            entry = repository.saveAndFlush(entry);
        }
        long id = entry.getId();
        return new ConfirmStatus(entry.getRefCode(), repository.countConfirmedReferrals(id),
                repository.queuePosition(id).orElse(null));
    }

    private String newRefCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder(REF_LENGTH);
            for (int i = 0; i < REF_LENGTH; i++) {
                sb.append(REF_ALPHABET.charAt(RANDOM.nextInt(REF_ALPHABET.length())));
            }
            String code = sb.toString();
            if (!repository.existsByRefCode(code)) return code;
        }
        throw new IllegalStateException("Não deu para gerar um código de indicação único.");
    }

    /** Código vindo da URL: minúsculas, só letras e números, 4 a 16 caracteres; fora disso é ignorado. */
    static String sanitizeRef(String s) {
        if (s == null) return null;
        String v = s.trim().toLowerCase(Locale.ROOT);
        return v.matches("[a-z0-9]{4,16}") ? v : null;
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** utm_medium e utm_campaign: a mesma limpeza da origem, mas até 60 caracteres. */
    static String sanitizeTag(String s) {
        if (s == null) return null;
        String clean = s.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "");
        if (clean.length() > 60) clean = clean.substring(0, 60);
        return clean.isEmpty() ? null : clean;
    }

    /** Guarda só o host de quem indicou, sem "www.", caminho ou query (que podem ter dados da pessoa). */
    static String referrerHost(String s) {
        if (s == null || s.isBlank()) return null;
        String v = s.trim().toLowerCase(Locale.ROOT);
        v = v.replaceFirst("^[a-z][a-z0-9+.-]*://", "");
        v = v.replaceFirst("^[^@/]*@", "");
        int cut = v.length();
        for (char c : new char[] {'/', '?', '#', ':'}) {
            int i = v.indexOf(c);
            if (i >= 0 && i < cut) cut = i;
        }
        v = v.substring(0, cut).replaceFirst("^www\\.", "");
        if (!v.matches("[a-z0-9.-]{1,100}") || !v.contains(".")) return null;
        return v;
    }

    /** Origem do cadastro: minúsculas, só [a-z0-9._-], até 40 caracteres; vazia vira null. */
    static String sanitizeSource(String s) {
        if (s == null) return null;
        String clean = s.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "");
        if (clean.length() > 40) clean = clean.substring(0, 40);
        return clean.isEmpty() ? null : clean;
    }
}
