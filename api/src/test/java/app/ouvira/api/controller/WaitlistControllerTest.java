package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.service.WaitlistCaptcha;
import app.ouvira.api.service.WaitlistService;
import app.ouvira.api.service.WaitlistService.JoinResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(WaitlistController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, app.ouvira.api.config.security.SecurityConfig.class})
class WaitlistControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean WaitlistService service;
    @MockitoBean WaitlistCaptcha captcha;

    private static RequestPostProcessor ip(String addr) {
        return r -> { r.setRemoteAddr(addr); return r; };
    }

    private org.springframework.test.web.servlet.ResultActions enviar(String json, String addr) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/waitlist").with(ip(addr))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void criado201() throws Exception {
        when(service.join(eq("ana@exemplo.com"), any(WaitlistService.Origin.class))).thenReturn(JoinResult.CREATED);
        enviar("{\"email\":\"ana@exemplo.com\"}", "10.0.0.1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void duplicado200() throws Exception {
        when(service.join(any(), any(WaitlistService.Origin.class))).thenReturn(JoinResult.ALREADY_EXISTS);
        enviar("{\"email\":\"ana@exemplo.com\"}", "10.0.0.2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void emailInvalido400ComMensagemEmPortugues() throws Exception {
        enviar("{\"email\":\"nao-e-email\"}", "10.0.0.3")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Esse e-mail não parece válido."));
        enviar("{}", "10.0.0.3").andExpect(status().isBadRequest());
    }

    @Test
    void origemLongaDemaisDa400EmPortugues() throws Exception {
        enviar("{\"email\":\"ana@exemplo.com\",\"source\":\"" + "s".repeat(51) + "\"}", "10.0.0.6")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Origem inválida."));
    }

    @Test
    void depoisDoLimite429() throws Exception {
        when(service.join(any(), any(WaitlistService.Origin.class))).thenReturn(JoinResult.CREATED);
        for (int i = 0; i < 5; i++) {
            enviar("{\"email\":\"ana@exemplo.com\"}", "10.0.0.4").andExpect(status().isCreated());
        }
        enviar("{\"email\":\"ana@exemplo.com\"}", "10.0.0.4")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").exists());
        enviar("{\"email\":\"ana@exemplo.com\"}", "10.0.0.5").andExpect(status().isCreated());
    }

    @Test
    void confirmaToken() throws Exception {
        when(service.confirm("abc")).thenReturn(new WaitlistService.ConfirmStatus("abcd2345", 2, 5L));
        mvc.perform(get("/api/waitlist/confirm").param("token", "abc").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.refCode").value("abcd2345"))
                .andExpect(jsonPath("$.referrals").value(2))
                .andExpect(jsonPath("$.position").value(5));
        org.mockito.Mockito.verify(service).confirm("abc");
    }

    @Test
    void linkAntigoAbertoNoNavegadorVaiParaAPaginaSemConfirmarAqui() throws Exception {
        when(service.confirmPageUrl("abc")).thenReturn("https://app.test/lista-de-espera/confirmar/?token=abc");
        mvc.perform(get("/api/waitlist/confirm").param("token", "abc")
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", "https://app.test/lista-de-espera/confirmar/?token=abc"));
        org.mockito.Mockito.verify(service, org.mockito.Mockito.never()).confirm(any());
    }

    @Test
    void confirmaTokenInvalido404() throws Exception {
        org.mockito.Mockito.doThrow(new NotFoundException("Link de confirmação inválido ou expirado."))
                .when(service).confirm("ruim");
        mvc.perform(get("/api/waitlist/confirm").param("token", "ruim").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Link de confirmação inválido ou expirado."));
    }

    @Test
    void corsSoParaOrigemConfigurada() throws Exception {
        mvc.perform(options("/api/waitlist").header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/waitlist").header("Origin", "http://evil.test")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void verificacaoRecusadaNaoCadastra() throws Exception {
        org.mockito.Mockito.doThrow(new BadRequestException("Não conseguimos confirmar que você é uma pessoa. Tente de novo."))
                .when(captcha).check("ruim");
        enviar("{\"email\":\"ana@exemplo.com\",\"turnstileToken\":\"ruim\"}", "10.9.9.1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Não conseguimos confirmar que você é uma pessoa. Tente de novo."));
        org.mockito.Mockito.verify(service, org.mockito.Mockito.never()).join(any(), any(WaitlistService.Origin.class));
    }
}
