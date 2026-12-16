package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.AuthResponse;
import app.ouvira.api.dto.UserResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.InviteException;
import app.ouvira.api.exception.TooManyRequestsException;
import app.ouvira.api.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class, app.ouvira.api.config.RequestIdFilter.class})
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;

    private static final AuthResponse OK = new AuthResponse("jwt", new UserResponse(1, null, "ana@exemplo.com", null));

    @Test
    void googleDevolveTokenEUsuario() throws Exception {
        when(service.loginWithGoogle("tok", null)).thenReturn(OK);
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content("{\"idToken\":\"tok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt"))
                .andExpect(jsonPath("$.user.email").value("ana@exemplo.com"));
    }

    @Test
    void googleSemTokenDa400() throws Exception {
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startDa204() throws Exception {
        mvc.perform(post("/api/auth/email/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"turnstileToken\":\"t\"}"))
                .andExpect(status().isNoContent());
        verify(service).startEmail("ana@exemplo.com", "t", null);
    }

    @Test
    void startEmailInvalido400() throws Exception {
        mvc.perform(post("/api/auth/email/start").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Esse e-mail não parece válido."));
    }

    @Test
    void turnstileLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/auth/email/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"turnstileToken\":\"" + "t".repeat(4097) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A verificação anti-robô pode ter até 4096 caracteres."));
    }

    @Test
    void startReenvioRapidoDa429() throws Exception {
        doThrow(new TooManyRequestsException("Aguarde 1 minuto para pedir um novo código."))
                .when(service).startEmail(any(), any(), any());
        mvc.perform(post("/api/auth/email/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("Aguarde 1 minuto para pedir um novo código."));
    }

    @Test
    void verifyOk() throws Exception {
        when(service.verifyEmail("ana@exemplo.com", "123456", null)).thenReturn(OK);
        mvc.perform(post("/api/auth/email/verify").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt"));
    }

    @Test
    void verifyRuimDa400Generico() throws Exception {
        when(service.verifyEmail(any(), any(), any())).thenThrow(new BadRequestException("Código inválido ou expirado."));
        mvc.perform(post("/api/auth/email/verify").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"code\":\"000000\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Código inválido ou expirado."));
    }

    @Test
    void logoutDa204SemToken() throws Exception {
        mvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void semConviteNoBetaDa403ComCodigoEstavel() throws Exception {
        when(service.verifyEmail("ana@exemplo.com", "123456", null))
                .thenThrow(new InviteException(InviteException.Code.INVITE_REQUIRED));
        mvc.perform(post("/api/auth/email/verify").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"code\":\"123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value("erro"))
                .andExpect(jsonPath("$.code").value("INVITE_REQUIRED"))
                .andExpect(jsonPath("$.message").value("O Ouvira está em beta fechado. Se você estiver na lista, vai receber o convite por e-mail."));
    }

    @Test
    void conviteDeOutroEmailDa403SemMostrarOEmailConvidado() throws Exception {
        when(service.loginWithGoogle("tok", "ABCD-EFGH-JKMN-PQRS"))
                .thenThrow(new InviteException(InviteException.Code.INVITE_EMAIL_MISMATCH));
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"tok\",\"inviteCode\":\"ABCD-EFGH-JKMN-PQRS\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITE_EMAIL_MISMATCH"))
                .andExpect(jsonPath("$.message").value(
                        "Este convite foi enviado para outro e-mail. Entre com o e-mail que recebeu o convite."))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void inviteCodeChegaAoServicoNasTresRotas() throws Exception {
        when(service.loginWithGoogle("tok", "ABCD-EFGH-JKMN-PQRS")).thenReturn(OK);
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"tok\",\"inviteCode\":\"ABCD-EFGH-JKMN-PQRS\"}"))
                .andExpect(status().isOk());
        doThrow(new InviteException(InviteException.Code.INVITE_EXPIRED)).when(service).startEmail("ana@exemplo.com", "t", "X");
        mvc.perform(post("/api/auth/email/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"turnstileToken\":\"t\",\"inviteCode\":\"X\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVITE_EXPIRED"));
    }

    @Test
    void erroSemCodigoNaoTrazOCampo() throws Exception {
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void respostaTrazXRequestIdGeradoOuEcoado() throws Exception {
        mvc.perform(post("/api/auth/logout"))
                .andExpect(header().string("X-Request-Id", org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
        mvc.perform(post("/api/auth/logout").header("X-Request-Id", "front-abc.123"))
                .andExpect(header().string("X-Request-Id", "front-abc.123"));
        mvc.perform(post("/api/auth/logout").header("X-Request-Id", "tem espaço\ne quebra"))
                .andExpect(header().string("X-Request-Id", org.hamcrest.Matchers.not("tem espaço\ne quebra")));
    }

    @Test
    void refreshLogadoDevolveTokenNovo() throws Exception {
        when(service.refresh(7L)).thenReturn(OK);
        mvc.perform(post("/api/auth/refresh").with(authentication(UsernamePasswordAuthenticationToken.authenticated(
                        new AuthUser(7, "ana@exemplo.com"), null, java.util.List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt"));
    }

    @Test
    void refreshSemTokenDa401() throws Exception {
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
    }
}
