package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.WebhookDeliveryResponse;
import app.ouvira.api.dto.WebhookRequest;
import app.ouvira.api.dto.WebhookResponse;
import app.ouvira.api.dto.WebhookUpdateRequest;
import app.ouvira.api.service.WebhookService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Webhooks de saída: cadastro, teste e registro de entregas. */
@RestController
public class WebhookController {

    private final WebhookService webhooks;

    public WebhookController(WebhookService webhooks) {
        this.webhooks = webhooks;
    }

    @GetMapping("/api/webhooks")
    public List<WebhookResponse> list(@AuthenticationPrincipal AuthUser user) {
        return webhooks.list(user.id());
    }

    @PostMapping("/api/webhooks")
    @ResponseStatus(HttpStatus.CREATED)
    public WebhookResponse create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody WebhookRequest request) {
        return webhooks.create(user.id(), request);
    }

    @PatchMapping("/api/webhooks/{id}")
    public WebhookResponse update(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
                                  @Valid @RequestBody WebhookUpdateRequest request) {
        return webhooks.update(user.id(), id, request);
    }

    @DeleteMapping("/api/webhooks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        webhooks.delete(user.id(), id);
    }

    @PostMapping("/api/webhooks/{id}/test")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public WebhookDeliveryResponse test(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return webhooks.test(user.id(), id);
    }

    @GetMapping("/api/webhooks/{id}/deliveries")
    public List<WebhookDeliveryResponse> deliveries(@AuthenticationPrincipal AuthUser user, @PathVariable long id) {
        return webhooks.deliveries(user.id(), id);
    }

    @PostMapping("/api/webhooks/{id}/deliveries/{deliveryId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public WebhookDeliveryResponse retry(@AuthenticationPrincipal AuthUser user, @PathVariable long id,
                                         @PathVariable long deliveryId) {
        return webhooks.retry(user.id(), id, deliveryId);
    }
}
