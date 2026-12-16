package app.ouvira.api.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.service.McpTokenService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(McpTokenController.class)
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
class McpTokenControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean McpTokenService tokens;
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

    @Test
    void nomeAcimaDe60Da400EmPortugues() throws Exception {
        var ana = authentication(UsernamePasswordAuthenticationToken.authenticated(
                new AuthUser(7, "ana@exemplo.com"), null, List.of()));
        mvc.perform(post("/api/mcp/tokens").with(ana).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "n".repeat(61) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O nome pode ter no máximo 60 caracteres."));
    }

    @Test
    void revogarPeloUuidENuncaPeloNumero() throws Exception {
        var ana = authentication(UsernamePasswordAuthenticationToken.authenticated(
                new AuthUser(7, "ana@exemplo.com"), null, List.of()));
        java.util.UUID publico = java.util.UUID.randomUUID();
        org.mockito.Mockito.when(mcpTokenRepository.findIdByPublicId(publico)).thenReturn(java.util.Optional.of(3L));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/mcp/tokens/" + publico).with(ana))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(tokens).revoke(7L, 3L);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/mcp/tokens/3").with(ana))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Token não encontrado."));
        org.mockito.Mockito.verifyNoMoreInteractions(tokens);
    }
}
