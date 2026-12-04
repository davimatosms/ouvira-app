package app.ouvira.api.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cifra os tokens das integrações com AES-256-GCM. A chave vem de {@code INTEGRATIONS_ENC_KEY}
 * (32 bytes em base64, ex.: {@code openssl rand -base64 32}). Sem chave válida, {@link #enabled()} é false
 * e as integrações aparecem como indisponíveis, sem derrubar a API.
 * Formato guardado: base64(IV de 12 bytes + texto cifrado + tag). O contexto (AAD) amarra o token ao dono e ao serviço.
 */
@Component
public class TokenCipher {

    private static final Logger log = LoggerFactory.getLogger(TokenCipher.class);
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public TokenCipher(@Value("${ouvira.integrations.enc-key:}") String base64Key) {
        SecretKeySpec parsed = null;
        if (base64Key != null && !base64Key.isBlank()) {
            try {
                byte[] raw = Base64.getDecoder().decode(base64Key.trim());
                if (raw.length == 32) parsed = new SecretKeySpec(raw, "AES");
                else log.warn("INTEGRATIONS_ENC_KEY precisa ter 32 bytes em base64; integrações desativadas.");
            } catch (IllegalArgumentException e) {
                log.warn("INTEGRATIONS_ENC_KEY não é base64 válido; integrações desativadas.");
            }
        }
        this.key = parsed;
    }

    public boolean enabled() {
        return key != null;
    }

    public String encrypt(String plain, String context) {
        requireKey();
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            c.updateAAD(context.getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar o token.", e);
        }
    }

    /** @throws GeneralSecurityException chave trocada, contexto diferente ou dado adulterado */
    public String decrypt(String stored, String context) throws GeneralSecurityException {
        requireKey();
        byte[] in;
        try {
            in = Base64.getDecoder().decode(stored);
        } catch (IllegalArgumentException e) {
            throw new GeneralSecurityException("Token guardado inválido.", e);
        }
        if (in.length <= IV_BYTES) throw new GeneralSecurityException("Token guardado inválido.");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, in, 0, IV_BYTES));
        c.updateAAD(context.getBytes(StandardCharsets.UTF_8));
        return new String(c.doFinal(in, IV_BYTES, in.length - IV_BYTES), StandardCharsets.UTF_8);
    }

    private void requireKey() {
        if (key == null) throw new IllegalStateException("INTEGRATIONS_ENC_KEY não configurada.");
    }
}
