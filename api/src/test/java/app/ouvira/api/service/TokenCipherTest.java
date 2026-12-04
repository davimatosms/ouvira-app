package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import java.security.GeneralSecurityException;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class TokenCipherTest {

    static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void cifraEDecifraComOMesmoContexto() throws Exception {
        TokenCipher c = new TokenCipher(KEY);
        String enc = c.encrypt("segredo-do-notion", "1:NOTION");
        assertFalse(enc.contains("segredo"));
        assertEquals("segredo-do-notion", c.decrypt(enc, "1:NOTION"));
    }

    @Test
    void cadaCifragemUsaUmIvNovo() {
        TokenCipher c = new TokenCipher(KEY);
        assertNotEquals(c.encrypt("x", "1:SLACK"), c.encrypt("x", "1:SLACK"));
    }

    @Test
    void contextoDeOutroUsuarioOuServicoNaoAbre() {
        TokenCipher c = new TokenCipher(KEY);
        String enc = c.encrypt("x", "1:NOTION");
        assertThrows(GeneralSecurityException.class, () -> c.decrypt(enc, "2:NOTION"));
        assertThrows(GeneralSecurityException.class, () -> c.decrypt(enc, "1:SLACK"));
    }

    @Test
    void chaveTrocadaNaoAbre() {
        String enc = new TokenCipher(KEY).encrypt("x", "1:NOTION");
        byte[] raw = new byte[32];
        raw[0] = 7;
        TokenCipher other = new TokenCipher(Base64.getEncoder().encodeToString(raw));
        assertThrows(GeneralSecurityException.class, () -> other.decrypt(enc, "1:NOTION"));
    }

    @Test
    void semChaveOuComChaveInvalidaFicaDesativado() {
        assertFalse(new TokenCipher("").enabled());
        assertFalse(new TokenCipher(null).enabled());
        assertFalse(new TokenCipher("nao-e-base64!!").enabled());
        assertFalse(new TokenCipher(Base64.getEncoder().encodeToString(new byte[16])).enabled());
        assertTrue(new TokenCipher(KEY).enabled());
        assertThrows(IllegalStateException.class, () -> new TokenCipher("").encrypt("x", "c"));
    }
}
