package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.PreferencesRequest;
import app.ouvira.api.dto.PreferencesResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.service.UnsubscribeTokens;
import app.ouvira.api.service.UserService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest({MeController.class, UnsubscribeController.class})
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
class PreferencesControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean UserService service;
    @MockitoBean UnsubscribeTokens tokens;

    private static RequestPostProcessor logado() {
        return authentication(UsernamePasswordAuthenticationToken.authenticated(
                new AuthUser(7, "ana@exemplo.com"), null, List.of()));
    }

    @Test
    void lePreferencias() throws Exception {
        when(service.preferences(7)).thenReturn(new PreferencesResponse(true, true, false));
        mvc.perform(get("/api/me/preferences").with(logado()))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"notifyEmail\":true,\"recapEmail\":true,\"weeklyEmail\":false}", true));
    }

    @Test
    void atualizaSoOQueVeio() throws Exception {
        when(service.updatePreferences(eq(7L), any())).thenReturn(new PreferencesResponse(true, false, true));
        mvc.perform(put("/api/me/preferences").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recapEmail\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recapEmail").value(false));
        verify(service).updatePreferences(7L, new PreferencesRequest(null, false, null));
    }

    @Test
    void preferenciasExigemLogin() throws Exception {
        mvc.perform(get("/api/me/preferences")).andExpect(status().isUnauthorized());
    }

    @Test
    void descadastroDaSemanaFuncionaSemLogin() throws Exception {
        when(tokens.verify("tok")).thenReturn(Optional.of(7L));
        mvc.perform(get("/api/public/unsubscribe").param("token", "tok"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("descadastrado")));
        verify(service).updatePreferences(7L, new PreferencesRequest(null, null, false));
    }

    @Test
    void descadastroComTokenInvalidoDa400() throws Exception {
        when(tokens.verify("ruim")).thenReturn(Optional.empty());
        mvc.perform(get("/api/public/unsubscribe").param("token", "ruim")).andExpect(status().isBadRequest());
    }
}
