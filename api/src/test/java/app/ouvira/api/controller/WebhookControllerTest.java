package app.ouvira.api.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.WebhookDeliveryResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.service.WebhookService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(WebhookController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
class WebhookControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean WebhookService webhooks;

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    private static final String RETRY = "/api/webhooks/5/deliveries/9/retry";

    @Test
    void reenviarDevolve202ComAEntregaNova() throws Exception {
        when(webhooks.retry(1L, 5L, 9L)).thenReturn(new WebhookDeliveryResponse(
                12L, "meeting.ready", "PENDING", 0, null, null, OffsetDateTime.now(), OffsetDateTime.now(), null));
        mvc.perform(post(RETRY).with(ana()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void entregaDeOutraPessoaDa404() throws Exception {
        when(webhooks.retry(1L, 5L, 9L)).thenThrow(new NotFoundException("Entrega não encontrada."));
        mvc.perform(post(RETRY).with(ana())).andExpect(status().isNotFound());
    }

    @Test
    void endpointInativoOuEntregaQueNaoFalhouDa409() throws Exception {
        when(webhooks.retry(1L, 5L, 9L)).thenThrow(new ConflictException("Este webhook está desativado. Reative antes de reenviar."));
        mvc.perform(post(RETRY).with(ana()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Este webhook está desativado. Reative antes de reenviar."));
    }

    @Test
    void semLoginNaoReenvia() throws Exception {
        mvc.perform(post(RETRY)).andExpect(status().isUnauthorized());
    }

    @Test
    void urlLongaDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/webhooks").with(ana()).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + "u".repeat(2001) + "\",\"events\":[\"meeting.ready\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A URL é muito longa."));
    }
}
