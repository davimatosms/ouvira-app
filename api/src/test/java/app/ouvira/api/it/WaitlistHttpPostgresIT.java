package app.ouvira.api.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.service.EmailSender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * POST /api/waitlist de ponta a ponta, como a landing chama: origem do site, e-mail salvo na tabela waitlist
 * mesmo quando o envio da confirmação falha (cota do SMTP), e repetição sem erro.
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@AutoConfigureMockMvc
@TestPropertySource(properties = "ouvira.cors-origins=https://ouvira.matosstudio.tech")
class WaitlistHttpPostgresIT extends PostgresIT {

    private static final String SITE = "https://ouvira.matosstudio.tech";

    @Autowired MockMvc mvc;
    @MockitoBean EmailSender emailSender;

    @Test
    void landingSalvaOEmailMesmoSemConseguirEnviarAConfirmacao() throws Exception {
        doThrow(new MailSendException("cota do SMTP")).when(emailSender).sendWaitlistConfirmation(anyString(), anyString());
        String body = "{\"email\":\"Lancamento@Exemplo.com\",\"source\":\"hero\"}";

        mvc.perform(post("/api/waitlist").header(HttpHeaders.ORIGIN, SITE)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, SITE));

        Integer salvos = jdbc.queryForObject(
                "select count(*) from waitlist where email = 'lancamento@exemplo.com' and source = 'hero'", Integer.class);
        assertThat(salvos).isEqualTo(1);

        mvc.perform(post("/api/waitlist").header(HttpHeaders.ORIGIN, SITE)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from waitlist where email = 'lancamento@exemplo.com'", Integer.class))
                .isEqualTo(1);
    }
}
