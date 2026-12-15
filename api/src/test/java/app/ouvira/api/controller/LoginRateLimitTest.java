package app.ouvira.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Limite por IP nas rotas de login (issue #129). */
@WebMvcTest(AuthController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class, app.ouvira.api.config.RequestIdFilter.class})
@TestPropertySource(properties = {
        "ouvira.auth.rate-limit.email-start-per-minute=3",
        "ouvira.auth.rate-limit.email-verify-per-minute=4",
        "ouvira.auth.rate-limit.google-per-minute=2"})
class LoginRateLimitTest {

    private static final String MSG = "Muitas tentativas. Espere um minuto e tente de novo.";

    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;

    private ResultActions enviar(String rota, String json, String ip) throws Exception {
        return mvc.perform(post(rota).with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void startPassaDoLimiteDa429EmPortugues() throws Exception {
        String json = "{\"email\":\"ana@exemplo.com\",\"turnstileToken\":\"t\"}";
        for (int i = 0; i < 3; i++) enviar("/api/auth/email/start", json, "10.1.0.1").andExpect(status().isNoContent());
        enviar("/api/auth/email/start", json, "10.1.0.1")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(MSG));
        // outro IP não é afetado
        enviar("/api/auth/email/start", json, "10.1.0.2").andExpect(status().isNoContent());
    }

    @Test
    void verifyPassaDoLimiteDa429MesmoTrocandoOEmail() throws Exception {
        for (int i = 0; i < 4; i++) {
            enviar("/api/auth/email/verify", "{\"email\":\"a" + i + "@exemplo.com\",\"code\":\"123456\"}", "10.2.0.1")
                    .andExpect(status().isOk());
        }
        enviar("/api/auth/email/verify", "{\"email\":\"b@exemplo.com\",\"code\":\"123456\"}", "10.2.0.1")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(MSG));
        enviar("/api/auth/email/verify", "{\"email\":\"b@exemplo.com\",\"code\":\"123456\"}", "10.2.0.2")
                .andExpect(status().isOk());
    }

    @Test
    void googlePassaDoLimiteDa429() throws Exception {
        String json = "{\"idToken\":\"tok\"}";
        for (int i = 0; i < 2; i++) enviar("/api/auth/google", json, "10.3.0.1").andExpect(status().isOk());
        enviar("/api/auth/google", json, "10.3.0.1").andExpect(status().isTooManyRequests());
        enviar("/api/auth/google", json, "10.3.0.2").andExpect(status().isOk());
    }

    @Test
    void cadaRotaTemSeuProprioContador() throws Exception {
        String start = "{\"email\":\"ana@exemplo.com\",\"turnstileToken\":\"t\"}";
        for (int i = 0; i < 3; i++) enviar("/api/auth/email/start", start, "10.4.0.1").andExpect(status().isNoContent());
        enviar("/api/auth/email/verify", "{\"email\":\"ana@exemplo.com\",\"code\":\"123456\"}", "10.4.0.1")
                .andExpect(status().isOk());
        enviar("/api/auth/google", "{\"idToken\":\"tok\"}", "10.4.0.1").andExpect(status().isOk());
    }
}
