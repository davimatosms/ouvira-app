package app.ouvira.api.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.service.TaskService;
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

@WebMvcTest(TaskController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, SecurityConfig.class})
class TaskControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean TaskService tasks;

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    @Test
    void listaFiltrandoPorDone() throws Exception {
        when(tasks.list(1L, false)).thenReturn(List.of(
                new TaskResponse(1L, 3L, "Daily", "Fazer X", "Ana", null, false, 10)));
        mvc.perform(get("/api/tasks").param("done", "false").with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].meetingTitle").value("Daily"))
                .andExpect(jsonPath("$[0].done").value(false));
    }

    @Test
    void listaSemFiltro() throws Exception {
        when(tasks.list(1L, null)).thenReturn(List.of());
        mvc.perform(get("/api/tasks").with(ana())).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void marcaComoFeita() throws Exception {
        when(tasks.setDone(1L, 1L, true)).thenReturn(new TaskResponse(1L, 3L, "Daily", "Fazer X", "Ana", null, true, null));
        mvc.perform(patch("/api/tasks/1").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"done\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));
    }

    @Test
    void idDeTarefaQueNaoENumeroRetorna400() throws Exception {
        mvc.perform(patch("/api/tasks/abc").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"done\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("erro"))
                .andExpect(jsonPath("$.message").value("Id inválido."));
    }

    @Test
    void tarefaDeOutraPessoaRetorna404() throws Exception {
        when(tasks.setDone(1L, 9L, true)).thenThrow(new NotFoundException("Tarefa não encontrada."));
        mvc.perform(patch("/api/tasks/9").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"done\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void semDoneRetorna400() throws Exception {
        mvc.perform(patch("/api/tasks/1").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
