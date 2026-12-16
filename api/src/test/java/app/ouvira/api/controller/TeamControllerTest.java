package app.ouvira.api.controller;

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

    @Autowired MockMvc mvc;
    @MockitoBean TeamService teams;
    @MockitoBean MeetingService meetings;
    @MockitoBean TaskService tasks;

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    @Test
    void criaEquipe() throws Exception {
        when(teams.create(1L, "Produto")).thenReturn(new TeamResponse(5L, "Produto", "dono", 1, OffsetDateTime.now()));
        mvc.perform(post("/api/teams").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Produto\"}"))
                .andExpect(status().isCreated())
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
        mvc.perform(get("/api/teams/9").with(ana()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Equipe não encontrada."));
    }

    @Test
    void membroNaoApagaRetorna403() throws Exception {
        doThrow(new ForbiddenException("Só o dono da equipe pode fazer isso.")).when(teams).delete(1L, 5L);
        mvc.perform(delete("/api/teams/5").with(ana()))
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
        mvc.perform(get("/api/meetings").param("scope", "equipe:5").with(ana()))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        when(meetings.list(1L, null, null)).thenReturn(List.of());
        mvc.perform(get("/api/meetings").param("scope", "minhas").with(ana())).andExpect(status().isOk());
    }

    @Test
    void escopoDeEquipeDeOutroRetorna404ETarefasTambem() throws Exception {
        when(teams.tasks(1L, 8L, null)).thenThrow(new NotFoundException("Equipe não encontrada."));
        mvc.perform(get("/api/tasks").param("scope", "equipe:8").with(ana())).andExpect(status().isNotFound());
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
    }
}
