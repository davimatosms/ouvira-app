package app.ouvira.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.service.WaitlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** CORS_ORIGINS aceita origens exatas e padrões (previews do Cloudflare Pages). */
@WebMvcTest(WaitlistController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, app.ouvira.api.config.security.SecurityConfig.class})
class CorsTest {

    @Autowired MockMvc mvc;
    @MockitoBean WaitlistService service;

    private org.springframework.test.web.servlet.ResultActions preflight(String origin) throws Exception {
        return mvc.perform(options("/api/waitlist")
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "Content-Type"));
    }

    @Test
    void origemExataPassa() throws Exception {
        preflight("http://localhost:3000")
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    @Test
    void previewDoPagesPassaPeloPadrao() throws Exception {
        preflight("https://abc123.ouvira.pages.dev")
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://abc123.ouvira.pages.dev"));
    }

    @Test
    void origemDesconhecidaEhRecusada() throws Exception {
        preflight("https://malicioso.example")
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
