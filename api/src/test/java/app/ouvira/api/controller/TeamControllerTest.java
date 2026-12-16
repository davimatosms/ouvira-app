package app.ouvira.api.controller;

import static app.ouvira.api.support.IdsDeTeste.u;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.TeamResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.ForbiddenException;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.service.MeetingService;
import app.ouvira.api.service.TaskService;
import app.ouvira.api.service.TeamService;
import java.time.OffsetDateTime;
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

@WebMvcTest({TeamController.class, ScopeController.class})
@Import({app.ouvira.api.service.PublicIds.class, WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class})
class TeamControllerTest {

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

    static final java.util.UUID EQUIPE = java.util.UUID.fromString("7d1f6c1e-2b6a-4c55-9a51-0c0b3f1c2a10");
    static final java.util.UUID CONVITE = java.util.UUID.fromString("0f3e3a8e-7c41-4d6c-8f2d-3f8a7a9b1c22");
    static final java.util.UUID PESSOA = java.util.UUID.fromString("5b2d0a77-1e1c-4b0e-9d61-8a4c3e2f7b33");

    @Autowired MockMvc mvc;
    @MockitoBean TeamService teams;
    @MockitoBean MeetingService meetings;
    @MockitoBean TaskService tasks;

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    @Test
    void criaEquipe() throws Exception {
        when(teams.create(1L, "Produto")).thenReturn(new TeamResponse(EQUIPE, "Produto", "dono", 1, OffsetDateTime.now()));
        mvc.perform(post("/api/teams").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Produto\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(EQUIPE.toString()))
                .andExpect(jsonPath("$.role").value("dono"))
                .andExpect(jsonPath("$.memberCount").value(1));
    }

    @Test
    void nomeVazioRetorna400() throws Exception {
        mvc.perform(post("/api/teams").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nomeLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/teams").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "n".repeat(81) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O nome da equipe pode ter até 80 caracteres."));
    }

    @Test
    void quemNaoEMembroRecebe404() throws Exception {
        when(teams.get(1L, 9L)).thenThrow(new NotFoundException("Equipe não encontrada."));
        mvc.perform(get("/api/teams/" + u(9)).with(ana()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Equipe não encontrada."));
    }

    @Test
    void membroNaoApagaRetorna403() throws Exception {
        doThrow(new ForbiddenException("Só o dono da equipe pode fazer isso.")).when(teams).delete(1L, 5L);
        mvc.perform(delete("/api/teams/" + u(5)).with(ana()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Só o dono da equipe pode fazer isso."));
    }

    @Test
    void semLoginRetorna401() throws Exception {
        mvc.perform(get("/api/teams")).andExpect(status().isUnauthorized());
    }

    @Test
    void escopoDeEquipeNaListagemDeReunioes() throws Exception {
        when(teams.meetings(1L, 5L, null, null)).thenReturn(List.of());
        mvc.perform(get("/api/meetings").param("scope", "equipe:" + u(5)).with(ana()))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        when(meetings.list(1L, null, null)).thenReturn(List.of());
        mvc.perform(get("/api/meetings").param("scope", "minhas").with(ana())).andExpect(status().isOk());
    }

    @Test
    void escopoDeEquipeDeOutroRetorna404ETarefasTambem() throws Exception {
        when(teams.tasks(1L, 8L, null)).thenThrow(new NotFoundException("Equipe não encontrada."));
        mvc.perform(get("/api/tasks").param("scope", "equipe:" + u(8)).with(ana())).andExpect(status().isNotFound());
        when(tasks.list(1L, true)).thenReturn(List.of());
        mvc.perform(get("/api/tasks").param("scope", "minhas").param("done", "true").with(ana()))
                .andExpect(status().isOk());
    }

    @Test
    void escopoInvalidoRetorna400() throws Exception {
        mvc.perform(get("/api/meetings").param("scope", "todas").with(ana()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Escopo inválido. Use minhas ou equipe:{id}."));
        mvc.perform(get("/api/tasks").param("scope", "equipe:abc").with(ana())).andExpect(status().isBadRequest());
        // o número antigo saiu com a transição do #161
        mvc.perform(get("/api/meetings").param("scope", "equipe:5").with(ana())).andExpect(status().isBadRequest());
    }

    @Test
    void rotasDeEquipeAceitamUuid() throws Exception {
        when(teamRepository.findIdByPublicId(EQUIPE)).thenReturn(java.util.Optional.of(5L));
        when(teamInviteRepository.findIdByPublicId(CONVITE)).thenReturn(java.util.Optional.of(12L));
        when(appUserRepository.findIdByPublicId(PESSOA)).thenReturn(java.util.Optional.of(3L));
        when(teams.get(1L, 5L)).thenReturn(new TeamResponse(EQUIPE, "Produto", "dono", 2, OffsetDateTime.now()));

        mvc.perform(get("/api/teams/" + EQUIPE).with(ana()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(EQUIPE.toString()));
        mvc.perform(delete("/api/teams/" + EQUIPE + "/members/" + PESSOA).with(ana())).andExpect(status().isNoContent());
        org.mockito.Mockito.verify(teams).removeMember(1L, 5L, 3L);
        mvc.perform(delete("/api/teams/" + EQUIPE + "/invites/" + CONVITE).with(ana())).andExpect(status().isNoContent());
        org.mockito.Mockito.verify(teams).cancelInvite(1L, 5L, 12L);
        mvc.perform(post("/api/team-invites/" + CONVITE + "/decline").with(ana())).andExpect(status().isNoContent());
        org.mockito.Mockito.verify(teams).decline(1L, 12L);
        mvc.perform(get("/api/meetings").param("scope", "equipe:" + EQUIPE).with(ana())).andExpect(status().isOk());
        org.mockito.Mockito.verify(teams).meetings(1L, 5L, null, null);
    }

    @Test
    void uuidDeEquipeDesconhecidoDa404() throws Exception {
        when(teamRepository.findIdByPublicId(org.mockito.ArgumentMatchers.any())).thenReturn(java.util.Optional.empty());
        mvc.perform(get("/api/teams/" + java.util.UUID.randomUUID()).with(ana()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Equipe não encontrada."));
        mvc.perform(post("/api/team-invites/nao-e-uuid/accept").with(ana()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Convite não encontrado."));
    }
}
