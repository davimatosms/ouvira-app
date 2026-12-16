package app.ouvira.api.controller;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.TrainingConsentResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.service.TrainingConsentService;
import java.time.Instant;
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

@WebMvcTest(TrainingConsentController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
class TrainingConsentControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean TrainingConsentService service;

    private static RequestPostProcessor ana() {
        return authentication(UsernamePasswordAuthenticationToken.authenticated(
                new AuthUser(7, "ana@exemplo.com"), null, List.of()));
    }

    @Test
    void semLoginDa401() throws Exception {
        mvc.perform(get("/api/me/training-consent")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/me/training-consent").contentType(MediaType.APPLICATION_JSON)
                .content("{\"accepted\":true,\"version\":\"v1\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void getDevolveDesligadoPorPadrao() throws Exception {
        when(service.get(7)).thenReturn(new TrainingConsentResponse(false, null, null, "v1"));
        mvc.perform(get("/api/me/training-consent").with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(false))
                .andExpect(jsonPath("$.acceptedAt").doesNotExist())
                .andExpect(jsonPath("$.currentVersion").value("v1"));
    }

    @Test
    void putAceita() throws Exception {
        when(service.set(7, true, "v1")).thenReturn(
                new TrainingConsentResponse(true, Instant.parse("2026-12-04T12:00:00Z"), "v1", "v1"));
        mvc.perform(put("/api/me/training-consent").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true,\"version\":\"v1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true))
                .andExpect(jsonPath("$.version").value("v1"))
                .andExpect(jsonPath("$.acceptedAt").value("2026-12-04T12:00:00Z"));
    }

    @Test
    void putVersaoErradaDa400EmPortugues() throws Exception {
        when(service.set(7, true, "velha")).thenThrow(new BadRequestException("O texto do aceite mudou."));
        mvc.perform(put("/api/me/training-consent").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true,\"version\":\"velha\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void putSemAcceptedDa400() throws Exception {
        mvc.perform(put("/api/me/training-consent").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void versaoLongaDemaisDa400EmPortugues() throws Exception {
        mvc.perform(put("/api/me/training-consent").with(ana()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true,\"version\":\"" + "v".repeat(41) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A versão do texto pode ter até 40 caracteres."));
    }
}
