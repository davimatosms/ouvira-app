package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ParticipantEmailTokensTest {

    /** Chave só de teste, montada aqui para não parecer um segredo no código. */
    static final String CHAVE = "teste-".repeat(8);

    ParticipantEmailTokens tokens = new ParticipantEmailTokens(CHAVE);

    @Test
    void tokenVoltaOEmailNormalizado() {
        String t = tokens.issue("  Ana.Souza@Empresa.com ");
        assertThat(tokens.verify(t)).contains("ana.souza@empresa.com");
    }

    @Test
    void recusaTokenAlteradoOuDeOutroSegredo() {
        String t = tokens.issue("ana@x.com");
        String outroEmail = tokens.issue("bia@x.com").split("\\.")[0] + "." + t.split("\\.")[1];
        assertThat(tokens.verify(outroEmail)).isEmpty();
        assertThat(new ParticipantEmailTokens("outra-".repeat(8)).verify(t)).isEmpty();
        assertThat(tokens.verify(null)).isEmpty();
        assertThat(tokens.verify("lixo")).isEmpty();
        assertThat(tokens.verify("%%%.###")).isEmpty();
    }

    @Test
    void naoValeComoTokenDoResumoDaSemana() {
        UnsubscribeTokens semanal = new UnsubscribeTokens(CHAVE);
        assertThat(tokens.verify(semanal.issue(42L))).isEmpty();
    }
}
