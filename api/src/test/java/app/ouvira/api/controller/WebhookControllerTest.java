package app.ouvira.api.controller;

import static org.mockito.Mockito.verifyNoInteractions;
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
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(WebhookController.class)
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
class WebhookControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean WebhookService webhooks;
    @MockitoBean app.ouvira.api.repository.MeetingRepository meetingRepository;
    @MockitoBean app.ouvira.api.repository.TeamRepository teamRepository;
    @MockitoBean app.ouvira.api.repository.TeamInviteRepository teamInviteRepository;
    @MockitoBean app.ouvira.api.repository.AppUserRepository appUserRepository;
    @MockitoBean app.ouvira.api.repository.TaskRepository taskRepository;
    @MockitoBean app.ouvira.api.repository.BotSessionRepository botSessionRepository;
    @MockitoBean app.ouvira.api.repository.WebhookEndpointRepository webhookEndpointRepository;
    @MockitoBean app.ouvira.api.repository.WebhookDeliveryRepository webhookDeliveryRepository;
    @MockitoBean app.ouvira.api.repository.McpTokenRepository mcpTokenRepository;
    @MockitoBean app.ouvira.api.repository.CalendarEventRepository calendarEventRepository;

    static final UUID HOOK = UUID.fromString("00000000-0000-4000-8000-000000000005");
    static final UUID ENTREGA = UUID.fromString("00000000-0000-4000-8000-000000000009");
    static final UUID NOVA = UUID.fromString("00000000-0000-4000-8000-000000000012");

    @BeforeEach
    void ids() {
        when(webhookEndpointRepository.findIdByPublicId(HOOK)).thenReturn(Optional.of(5L));
        when(webhookDeliveryRepository.findIdByPublicId(ENTREGA)).thenReturn(Optional.of(9L));
    }

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    private static final String RETRY = "/api/webhooks/" + HOOK + "/deliveries/" + ENTREGA + "/retry";

    @Test
    void reenviarDevolve202ComAEntregaNova() throws Exception {
        when(webhooks.retry(1L, 5L, 9L)).thenReturn(new WebhookDeliveryResponse(
                NOVA, "meeting.ready", "PENDING", 0, null, null, OffsetDateTime.now(), OffsetDateTime.now(), null));
        mvc.perform(post(RETRY).with(ana()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(NOVA.toString()))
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

    @Test
    void idNumericoOuDesconhecidoDa404SemChegarAoServico() throws Exception {
        mvc.perform(post("/api/webhooks/5/deliveries/9/retry").with(ana())).andExpect(status().isNotFound());
        mvc.perform(post("/api/webhooks/" + UUID.randomUUID() + "/test").with(ana())).andExpect(status().isNotFound());
        mvc.perform(post("/api/webhooks/" + HOOK + "/deliveries/9/retry").with(ana()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Entrega não encontrada."));
        verifyNoInteractions(webhooks);
    }

    @Test
    void webhookDeOutraPessoaPeloUuidDa404() throws Exception {
        // o UUID existe, mas é de outra pessoa: o serviço não acha o endpoint com este dono
        when(webhooks.test(1L, 5L)).thenThrow(new NotFoundException("Webhook não encontrado."));
        mvc.perform(post("/api/webhooks/" + HOOK + "/test").with(ana()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Webhook não encontrado."));
    }
}
