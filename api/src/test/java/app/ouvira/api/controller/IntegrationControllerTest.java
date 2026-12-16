package app.ouvira.api.controller;

import static app.ouvira.api.support.IdsDeTeste.u;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.ConnectUrlResponse;
import app.ouvira.api.dto.ExportRequest;
import app.ouvira.api.dto.ExportResponse;
import app.ouvira.api.dto.IntegrationResponse;
import app.ouvira.api.dto.IntegrationTargetResponse;
import app.ouvira.api.dto.MeetingExportResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.ExportAlreadySentException;
import java.time.OffsetDateTime;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.IntegrationExceptionHandler;
import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationUnavailableException;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.service.IntegrationService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(IntegrationController.class)
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, IntegrationExceptionHandler.class, SecurityConfig.class})
class IntegrationControllerTest {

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

    @org.junit.jupiter.api.BeforeEach
    void idsPublicos() {
        app.ouvira.api.support.IdsDeTeste.traduz(meetingRepository, r -> r::findIdByPublicId);
        app.ouvira.api.support.IdsDeTeste.traduz(taskRepository, r -> r::findIdByPublicId);
        app.ouvira.api.support.IdsDeTeste.traduz(teamRepository, r -> r::findIdByPublicId);
    }

    @Autowired MockMvc mvc;
    @MockitoBean IntegrationService integrations;

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    @Test
    void rotasExigemLoginMenosOCallback() throws Exception {
        mvc.perform(get("/api/integrations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/integrations/notion/targets")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/integrations/notion")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/meetings/" + u(1) + "/export").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        when(integrations.handleCallback("notion", "c", "s", null)).thenReturn("https://app/app/integracoes?tipo=notion&status=ok");
        mvc.perform(get("/api/integrations/notion/callback").param("code", "c").param("state", "s"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://app/app/integracoes?tipo=notion&status=ok"));
    }

    @Test
    void listaOsServicos() throws Exception {
        when(integrations.list(1L)).thenReturn(List.of(
                new IntegrationResponse("notion", "Notion", true, true, "Equipe", null),
                new IntegrationResponse("slack", "Slack", false, false, null, null)));
        mvc.perform(get("/api/integrations").with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("notion"))
                .andExpect(jsonPath("$[0].connected").value(true))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void devolveAUrlDeConexao() throws Exception {
        when(integrations.connectUrl(1L, "notion")).thenReturn(new ConnectUrlResponse("https://notion/authorize"));
        mvc.perform(get("/api/integrations/notion/connect").with(ana()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.url").value("https://notion/authorize"));
    }

    @Test
    void indisponivelRetorna503ComCodigo() throws Exception {
        when(integrations.connectUrl(1L, "slack")).thenThrow(new IntegrationUnavailableException("Slack está indisponível neste servidor."));
        mvc.perform(get("/api/integrations/slack/connect").with(ana()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("INTEGRATION_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("Slack está indisponível neste servidor."));
    }

    @Test
    void trelloEntregaOTokenEDesconecta() throws Exception {
        when(integrations.connectWithToken(1L, "trello", "tok"))
                .thenReturn(new IntegrationResponse("trello", "Trello", true, true, "Ana", null));
        mvc.perform(post("/api/integrations/trello/token").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"tok\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.connected").value(true));
        mvc.perform(post("/api/integrations/trello/token").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/integrations/trello").with(ana())).andExpect(status().isNoContent());
    }

    @Test
    void listaDestinos() throws Exception {
        when(integrations.targets(1L, "trello")).thenReturn(List.of(new IntegrationTargetResponse("l1", "A fazer", "Produto")));
        mvc.perform(get("/api/integrations/trello/targets").with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("l1"))
                .andExpect(jsonPath("$[0].detail").value("Produto"));
    }

    @Test
    void exportaEValidaOCorpo() throws Exception {
        when(integrations.export(1L, 5L, new ExportRequest("trello", "l1", "tarefas")))
                .thenReturn(new ExportResponse("trello", "tarefas", 2, "https://trello.com/c/1"));
        mvc.perform(post("/api/meetings/" + u(5) + "/export").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"trello\",\"targetId\":\"l1\",\"conteudo\":\"tarefas\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2))
                .andExpect(jsonPath("$.url").value("https://trello.com/c/1"));
        mvc.perform(post("/api/meetings/" + u(5) + "/export").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"trello\",\"conteudo\":\"tarefas\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Escolha o destino."));
    }

    @Test
    void destinoLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/meetings/" + u(5) + "/export").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"trello\",\"targetId\":\"" + "d".repeat(201) + "\",\"conteudo\":\"tarefas\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O destino pode ter até 200 caracteres."));
    }

    @Test
    void envioRepetidoVira409EReenviarChegaAoServico() throws Exception {
        when(integrations.export(1L, 5L, new ExportRequest("trello", "l1", "tarefas")))
                .thenThrow(new ExportAlreadySentException("Esta reunião já foi enviada para esse destino. Confirme para enviar de novo."));
        mvc.perform(post("/api/meetings/" + u(5) + "/export").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"trello\",\"targetId\":\"l1\",\"conteudo\":\"tarefas\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EXPORT_ALREADY_SENT"));
        when(integrations.export(1L, 5L, new ExportRequest("trello", "l1", "tarefas", true)))
                .thenReturn(new ExportResponse("trello", "tarefas", 2, "https://trello.com/c/1"));
        mvc.perform(post("/api/meetings/" + u(5) + "/export").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"trello\",\"targetId\":\"l1\",\"conteudo\":\"tarefas\",\"reenviar\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2));
    }

    @Test
    void errosDoServicoExternoViramStatusCertos() throws Exception {
        when(integrations.targets(1L, "notion")).thenThrow(new IntegrationProviderException(IntegrationProviderException.Kind.AUTH, "Conecte de novo."));
        mvc.perform(get("/api/integrations/notion/targets").with(ana()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INTEGRATION_RECONNECT"));
        when(integrations.targets(1L, "slack")).thenThrow(new IntegrationProviderException(IntegrationProviderException.Kind.FAILED, "Falhou."));
        mvc.perform(get("/api/integrations/slack/targets").with(ana())).andExpect(status().isBadGateway());
        when(integrations.targets(1L, "trello")).thenThrow(new IntegrationProviderException(IntegrationProviderException.Kind.RATE_LIMIT, "Espere."));
        mvc.perform(get("/api/integrations/trello/targets").with(ana())).andExpect(status().isTooManyRequests());
    }

    @Test
    void historicoDeEnvios() throws Exception {
        when(integrations.exports(1L, 5L)).thenReturn(List.of(
                new MeetingExportResponse("notion", "resumo", 1, "https://notion.so/p", OffsetDateTime.now())));
        mvc.perform(get("/api/meetings/" + u(5) + "/exports").with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("notion"))
                .andExpect(jsonPath("$[0].createdCount").value(1));

        when(integrations.exports(1L, 6L)).thenThrow(new NotFoundException("Reunião não encontrada."));
        mvc.perform(get("/api/meetings/" + u(6) + "/exports").with(ana())).andExpect(status().isNotFound());
        mvc.perform(get("/api/meetings/" + u(5) + "/exports")).andExpect(status().isUnauthorized());
    }
}
