package app.ouvira.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.PlanResponse;
import app.ouvira.api.dto.SubscriptionResponse;
import app.ouvira.api.dto.UrlResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.InvalidWebhookException;
import app.ouvira.api.service.BillingService;
import app.ouvira.api.service.PlanService;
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

@WebMvcTest(BillingController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, SecurityConfig.class})
class BillingControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean PlanService plans;
    @MockitoBean BillingService billing;
    @MockitoBean app.ouvira.api.service.PublicIds ids;

    private static RequestPostProcessor logado() {
        return authentication(UsernamePasswordAuthenticationToken.authenticated(
                new AuthUser(7, "ana@exemplo.com"), null, List.of()));
    }

    @Test
    void planosSaoPublicos() throws Exception {
        when(plans.catalog()).thenReturn(List.of(new PlanResponse("PRO", "Pro", 3900, 2900, 1, 1200, 365, true, List.of("AUDIO_REPLAY"))));
        mvc.perform(get("/api/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("PRO"))
                .andExpect(jsonPath("$[0].priceMonthlyCents").value(3900))
                .andExpect(jsonPath("$[0].audioRetentionDays").value(365));
    }

    @Test
    void minhaAssinaturaExigeLogin() throws Exception {
        mvc.perform(get("/api/me/subscription")).andExpect(status().isUnauthorized());
    }

    @Test
    void minhaAssinatura() throws Exception {
        when(plans.subscription(7)).thenReturn(new SubscriptionResponse("FREE", "Grátis", null, null, null, null, 1, 1,
                null, false, false, 300, 12, 7, false, List.of(), null, null));
        mvc.perform(get("/api/me/subscription").with(logado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("FREE"))
                .andExpect(jsonPath("$.audioReplay").value(false))
                .andExpect(jsonPath("$.monthlyMinutes").value(300));
    }

    @Test
    void checkoutDevolveAUrl() throws Exception {
        when(billing.checkout(any(Long.class), any(), any())).thenReturn(new UrlResponse("https://pay/1"));
        mvc.perform(post("/api/billing/checkout").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plan\":\"PRO\",\"interval\":\"mensal\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://pay/1"));
    }

    @Test
    void checkoutDeEquipeTraduzOIdPublicoDaEquipe() throws Exception {
        String equipe = "7d1f6c1e-2b6a-4c55-9a51-0c0b3f1c2a10";
        when(ids.team(equipe)).thenReturn(50L);
        when(billing.checkout(any(Long.class), any(), org.mockito.ArgumentMatchers.eq(50L))).thenReturn(new UrlResponse("https://pay/2"));
        mvc.perform(post("/api/billing/checkout").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plan\":\"EQUIPE\",\"interval\":\"mensal\",\"seats\":3,\"teamId\":\"" + equipe + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://pay/2"));
    }

    @Test
    void statusDoCheckoutFechadoNoBeta() throws Exception {
        when(billing.checkoutOpen()).thenReturn(false);
        mvc.perform(get("/api/billing/status").with(logado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutOpen").value(false))
                .andExpect(jsonPath("$.message").value(BillingService.CHECKOUT_CLOSED));
    }

    @Test
    void statusDoCheckoutAberto() throws Exception {
        when(billing.checkoutOpen()).thenReturn(true);
        mvc.perform(get("/api/billing/status").with(logado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutOpen").value(true));
    }

    @Test
    void statusDoCheckoutExigeLogin() throws Exception {
        mvc.perform(get("/api/billing/status")).andExpect(status().isUnauthorized());
    }

    @Test
    void checkoutSemPlanoDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/billing/checkout").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"interval\":\"mensal\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Escolha um plano."));
    }

    @Test
    void checkoutPlanoLongoDemaisDa400EmPortugues() throws Exception {
        mvc.perform(post("/api/billing/checkout").with(logado()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plan\":\"" + "p".repeat(21) + "\",\"interval\":\"mensal\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O plano pode ter até 20 caracteres."));
    }

    @Test
    void portalExigeLogin() throws Exception {
        mvc.perform(post("/api/billing/portal")).andExpect(status().isUnauthorized());
    }

    @Test
    void webhookEPublicoEPassaOCorpoCruEAAssinatura() throws Exception {
        mvc.perform(post("/api/billing/webhook").contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", "t=1,v1=abc").content("{\"id\":\"evt_1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.received").value(true));
        verify(billing).handleWebhook("{\"id\":\"evt_1\"}", "t=1,v1=abc");
    }

    @Test
    void webhookComAssinaturaInvalidaDa400() throws Exception {
        org.mockito.Mockito.doThrow(new InvalidWebhookException("Assinatura inválida."))
                .when(billing).handleWebhook(any(), any());
        mvc.perform(post("/api/billing/webhook").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Assinatura inválida."));
    }
}
