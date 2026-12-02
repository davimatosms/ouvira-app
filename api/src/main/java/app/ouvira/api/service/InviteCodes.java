package app.ouvira.api.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Códigos de convite: 16 caracteres de um alfabeto sem letras confusas (sem I, L, O, 0, 1), ~79 bits,
 * mostrados em 4 grupos ({@code ABCD-EFGH-JKMN-PQRS}). No banco vai só o SHA-256 do código normalizado:
 * com tanta aleatoriedade não precisa de pepper.
 */
final class InviteCodes {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private InviteCodes() {}

    static String generate() {
        StringBuilder sb = new StringBuilder(LENGTH + 3);
        for (int i = 0; i < LENGTH; i++) {
            if (i > 0 && i % 4 == 0) sb.append('-');
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** Maiúsculas, sem espaços nem hífens. Devolve null se não tiver o formato de um código. */
    static String normalize(String raw) {
        if (raw == null) return null;
        String s = raw.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
        if (s.length() != LENGTH) return null;
        for (int i = 0; i < s.length(); i++) {
            if (ALPHABET.indexOf(s.charAt(i)) < 0) return null;
        }
        return s;
    }

    static String hash(String normalized) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
