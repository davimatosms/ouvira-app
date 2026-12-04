package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.TrainingConsentRequest;
import app.ouvira.api.dto.TrainingConsentResponse;
import app.ouvira.api.service.TrainingConsentService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/training-consent")
public class TrainingConsentController {

    private final TrainingConsentService service;

    public TrainingConsentController(TrainingConsentService service) {
        this.service = service;
    }

    @GetMapping
    public TrainingConsentResponse get(@AuthenticationPrincipal AuthUser user) {
        return service.get(user.id());
    }

    @PutMapping
    public TrainingConsentResponse put(@AuthenticationPrincipal AuthUser user,
                                       @Valid @RequestBody TrainingConsentRequest request) {
        return service.set(user.id(), request.accepted(), request.version());
    }
}
