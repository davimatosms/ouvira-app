package app.ouvira.api.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.MeResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.service.UserService;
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

@WebMvcTest(MeController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
class MeControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean UserService service;

    private static RequestPostProcessor logado() {
        return authentication(UsernamePasswordAuthenticationToken.authenticated(
                new AuthUser(7, "ana@exemplo.com"), null, List.of()));
    }

    private static MeResponse me(String name) {
        return new MeResponse(7, name, "ana@exemplo.com", null, new MeResponse.Usage(12, 600));
    }

    @Test
    void semTokenDa401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void getMeComUso() throws Exception {
        when(service.me(7)).thenReturn(me("Ana"));
        mvc.perform(get("/api/me").with(logado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@exemplo.com"))
                .andExpect(jsonPath("$.usage.minutesUsed").value(12))
                .andExpect(jsonPath("$.usage.minutesLimit").value(600));
    }

    @Test
    void patchAtualizaNome() throws Exception {
        when(service.rename(7, "Ana Silva")).thenReturn(me("Ana Silva"));
        mvc.perform(patch("/api/me").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ana Silva\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana Silva"));
    }

    @Test
    void patchNomeVazioDa400() throws Exception {
        mvc.perform(patch("/api/me").with(logado()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Informe seu nome."));
    }

    @Test
    void sairDeTodosOsDispositivosDa204() throws Exception {
        mvc.perform(post("/api/me/logout-all").with(logado())).andExpect(status().isNoContent());
        verify(service).logoutAll(7);
    }

    @Test
    void sairDeTodosSemLoginDa401() throws Exception {
        mvc.perform(post("/api/me/logout-all")).andExpect(status().isUnauthorized());
    }

    @Test
    void deleteDa204() throws Exception {
        mvc.perform(delete("/api/me").with(logado())).andExpect(status().isNoContent());
        verify(service).delete(7);
    }

    @Test
    void patchSoNotifyEmail() throws Exception {
        when(service.setNotifyEmail(7, false)).thenReturn(new MeResponse(7, "Ana", "ana@exemplo.com", null,
                new MeResponse.Usage(12, 600), false));
        mvc.perform(patch("/api/me").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notifyEmail\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifyEmail").value(false));
    }

    @Test
    void patchNomeComMaisDe80CaracteresDa400() throws Exception {
        mvc.perform(patch("/api/me").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "a".repeat(81) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Esse nome é longo demais."));
    }
}
