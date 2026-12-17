package app.ouvira.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import app.ouvira.api.service.EmailSuppressionService;
import app.ouvira.api.service.ParticipantEmailTokens;
import org.junit.jupiter.api.Test;

class ParticipantUnsubscribeControllerTest {

    /** Chave só de teste, montada aqui para não parecer um segredo no código. */
    static final String CHAVE = "teste-".repeat(8);

    ParticipantEmailTokens tokens = new ParticipantEmailTokens(CHAVE);
    EmailSuppressionService suppressions = mock(EmailSuppressionService.class);
    ParticipantUnsubscribeController controller = new ParticipantUnsubscribeController(tokens, suppressions);

    @Test
    void getSoMostraOBotaoENaoDescadastra() {
        var r = controller.confirm(tokens.issue("ana@x.com"));
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat(r.getBody()).contains("<form method=\"post\"").contains("ana@x.com").contains("noindex");
        verify(suppressions, never()).suppress(any());
    }

    @Test
    void postDescadastra() {
        var r = controller.unsubscribe(tokens.issue("ana@x.com"));
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat(r.getBody()).contains("Pronto, descadastrado");
        verify(suppressions).suppress("ana@x.com");
    }

    @Test
    void getDeQuemJaSaiuMostraPronto() {
        when(suppressions.isSuppressed("ana@x.com")).thenReturn(true);
        assertThat(controller.confirm(tokens.issue("ana@x.com")).getBody()).contains("Pronto, descadastrado");
    }

    @Test
    void tokenInvalidoDa400ENaoMexeEmNada() {
        assertThat(controller.confirm("x.y").getStatusCode().value()).isEqualTo(400);
        assertThat(controller.unsubscribe(null).getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(suppressions);
    }

    private static String any() {
        return org.mockito.ArgumentMatchers.any();
    }
}
