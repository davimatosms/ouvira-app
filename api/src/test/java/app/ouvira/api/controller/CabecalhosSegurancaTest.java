package app.ouvira.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.service.WaitlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Cabeçalhos de segurança em rota pública e em rota que pede login (#236). */
@WebMvcTest(WaitlistController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, app.ouvira.api.config.security.SecurityConfig.class})
class CabecalhosSegurancaTest {

    @Autowired MockMvc mvc;
    @MockitoBean WaitlistService service;
    @MockitoBean app.ouvira.api.service.WaitlistCaptcha captcha;

    private static void confere(ResultActions r) throws Exception {
        r.andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().doesNotExist("Strict-Transport-Security"));
    }

    @Test
    void rotaPublicaTemOsCabecalhos() throws Exception {
        confere(mvc.perform(post("/api/waitlist").secure(true)
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"a@b.com\"}")));
    }

    @Test
    void rotaProtegidaSemLoginTemOsCabecalhosENaoGuardaCache() throws Exception {
        confere(mvc.perform(get("/api/meetings").secure(true)));
        mvc.perform(get("/api/meetings").secure(true))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }
}
