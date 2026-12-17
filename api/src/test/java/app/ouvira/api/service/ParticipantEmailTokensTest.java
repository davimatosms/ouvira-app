package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ParticipantEmailTokensTest {

    ParticipantEmailTokens tokens = new ParticipantEmailTokens("segredo-de-teste-com-mais-de-32-caracteres!!");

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
        assertThat(new ParticipantEmailTokens("outro-segredo-com-mais-de-32-caracteres!!!!").verify(t)).isEmpty();
        assertThat(tokens.verify(null)).isEmpty();
        assertThat(tokens.verify("lixo")).isEmpty();
        assertThat(tokens.verify("%%%.###")).isEmpty();
    }

    @Test
    void naoValeComoTokenDoResumoDaSemana() {
        UnsubscribeTokens semanal = new UnsubscribeTokens("segredo-de-teste-com-mais-de-32-caracteres!!");
        assertThat(tokens.verify(semanal.issue(42L))).isEmpty();
    }
}
