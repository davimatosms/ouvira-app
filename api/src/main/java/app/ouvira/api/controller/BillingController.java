package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.BillingStatusResponse;
import app.ouvira.api.dto.CheckoutRequest;
import app.ouvira.api.dto.PlanResponse;
import app.ouvira.api.dto.SubscriptionResponse;
import app.ouvira.api.dto.UrlResponse;
import app.ouvira.api.service.BillingService;
import app.ouvira.api.service.PlanService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Planos e cobrança. O webhook é público: a segurança dele é a assinatura do corpo. */
@RestController
@RequestMapping("/api")
public class BillingController {

    private final PlanService plans;
    private final BillingService billing;
    private final app.ouvira.api.service.PublicIds ids;

    public BillingController(PlanService plans, BillingService billing, app.ouvira.api.service.PublicIds ids) {
        this.ids = ids;
        this.plans = plans;
        this.billing = billing;
    }

    /** Catálogo de planos (público: a landing e a página de planos mostram os mesmos preços). */
    @GetMapping("/plans")
    public List<PlanResponse> plans() {
        return plans.catalog();
    }

    @GetMapping("/me/subscription")
    public SubscriptionResponse subscription(@AuthenticationPrincipal AuthUser user) {
        return plans.subscription(user.id());
    }

    /** Se dá para assinar agora. No beta sem Stripe, a página de planos troca os botões por um aviso. */
    @GetMapping("/billing/status")
    public BillingStatusResponse status() {
        boolean open = billing.checkoutOpen();
        return new BillingStatusResponse(open, open ? null : BillingService.CHECKOUT_CLOSED);
    }

    @PostMapping("/billing/checkout")
    public UrlResponse checkout(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody CheckoutRequest request) {
        String raw = request.teamId();
        Long teamId = raw == null || raw.isBlank() ? null : ids.team(raw.trim());
        return billing.checkout(user.id(), request, teamId);
    }

    @PostMapping("/billing/portal")
    public UrlResponse portal(@AuthenticationPrincipal AuthUser user) {
        return billing.portal(user.id());
    }

    /** O corpo chega cru: a assinatura do Stripe é calculada sobre os bytes exatos. */
    @PostMapping("/billing/webhook")
    public ResponseEntity<Map<String, Object>> webhook(@RequestBody String payload,
                                                       @RequestHeader(value = "Stripe-Signature", required = false) String signature) {
        billing.handleWebhook(payload, signature);
        return ResponseEntity.ok(Map.of("received", true));
    }
}
