package app.ouvira.api.controller;

import static app.ouvira.api.support.IdsDeTeste.u;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.ParticipantEmailResult;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.service.ParticipantMailer;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(ParticipantEmailController.class)
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class})
@TestPropertySource(properties = "ouvira.participant-email.rate-limit-per-minute=2")
class ParticipantEmailControllerTest {

    /** Converte o id público (#161) no id interno. */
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

    @Autowired MockMvc mvc;
    @MockitoBean ParticipantMailer mailer;

    @org.junit.jupiter.api.BeforeEach
    void idsPublicos() {
        app.ouvira.api.support.IdsDeTeste.traduz(meetingRepository, r -> r::findIdByPublicId);
    }

    private static RequestPostProcessor user(long id) {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(id, "u" + id + "@x.com"), null, List.of()));
    }

    private ResultActions send(long userId, String json) throws Exception {
        return mvc.perform(post("/api/meetings/" + u(10) + "/participant-email/send").with(user(userId))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void enviaEDevolveSoContagens() throws Exception {
        when(mailer.sendManually(1L, 10L, List.of("a@x.com"))).thenReturn(new ParticipantEmailResult(1, 0, false));

        send(1, "{\"emails\":[\"a@x.com\"]}").andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(1))
                .andExpect(jsonPath("$.skipped").value(0))
                .andExpect(jsonPath("$.limitReached").value(false));
    }

    @Test
    void listaVaziaInvalidaOuGrandeDemais400() throws Exception {
        String muitos = "\"a@x.com\",".repeat(50) + "\"b@x.com\"";
        send(2, "{\"emails\":[]}").andExpect(status().isBadRequest());
        send(3, "{\"emails\":[\"sem-arroba\"]}").andExpect(status().isBadRequest());
        send(4, "{\"emails\":[" + muitos + "]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Informe até 50 e-mails de participantes."));
        verify(mailer, never()).sendManually(anyLong(), anyLong(), any());
    }

    @Test
    void terceiroEnvioNoMesmoMinutoLevas429SemAfetarALeitura() throws Exception {
        when(mailer.sendManually(anyLong(), anyLong(), any())).thenReturn(new ParticipantEmailResult(0, 1, false));
        when(mailer.canSendManually(5L, 10L)).thenReturn(true);

        send(5, "{\"emails\":[\"a@x.com\"]}").andExpect(status().isOk());
        send(5, "{\"emails\":[\"a@x.com\"]}").andExpect(status().isOk());
        send(5, "{\"emails\":[\"a@x.com\"]}").andExpect(status().isTooManyRequests());
        mvc.perform(get("/api/meetings/" + u(10) + "/participant-email").with(user(5)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void semLogin401() throws Exception {
        mvc.perform(post("/api/meetings/" + u(10) + "/participant-email/send")
                .contentType(MediaType.APPLICATION_JSON).content("{\"emails\":[\"a@x.com\"]}"))
                .andExpect(status().isUnauthorized());
    }
}
