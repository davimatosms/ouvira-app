package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.EmailSuppression;
import app.ouvira.api.repository.EmailSuppressionRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class EmailSuppressionServiceTest {

    /** Chave só de teste, montada aqui para não parecer um segredo no código. */
    static final String CHAVE = "teste-".repeat(8);

    EmailSuppressionRepository repo = mock(EmailSuppressionRepository.class);
    ParticipantEmailTokens tokens = new ParticipantEmailTokens(CHAVE);
    EmailSuppressionService service = new EmailSuppressionService(repo, tokens, "https://api.ouvira.app/");

    @Test
    void guardaSoOHashDoEmailNormalizado() {
        service.suppress(" Ana@X.com ");
        ArgumentCaptor<EmailSuppression> c = ArgumentCaptor.forClass(EmailSuppression.class);
        verify(repo).save(c.capture());
        assertThat(c.getValue().getEmailHash())
                .hasSize(64)
                .isEqualTo(EmailSuppressionService.hash("ana@x.com"))
                .doesNotContain("ana");
    }

    @Test
    void naoDuplicaQuemJaEstaDescadastrado() {
        when(repo.existsById(any())).thenReturn(true);
        service.suppress("ana@x.com");
        verify(repo, never()).save(any());
        assertThat(service.isSuppressed("ANA@x.com")).isTrue();
    }

    @Test
    void emailVazioContaComoDescadastrado() {
        assertThat(service.isSuppressed(" ")).isTrue();
        assertThat(service.isSuppressed(null)).isTrue();
    }

    @Test
    void linkDeDescadastroApontaParaAApi() {
        String url = service.unsubscribeUrl("ana@x.com");
        assertThat(url).startsWith("https://api.ouvira.app/api/public/descadastro?token=");
        assertThat(tokens.verify(url.substring(url.indexOf('=') + 1))).contains("ana@x.com");
    }
}
