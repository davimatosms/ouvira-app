package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.MeResponse;
import app.ouvira.api.dto.PreferencesRequest;
import app.ouvira.api.dto.PreferencesResponse;
import app.ouvira.api.dto.UpdateMeRequest;
import app.ouvira.api.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserService service;

    public MeController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public MeResponse me(@AuthenticationPrincipal AuthUser user) {
        return service.me(user.id());
    }

    @PatchMapping
    public MeResponse update(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody UpdateMeRequest request) {
        MeResponse result = null;
        if (request.name() != null) result = service.rename(user.id(), request.name());
        if (request.notifyEmail() != null) result = service.setNotifyEmail(user.id(), request.notifyEmail());
        return result != null ? result : service.me(user.id());
    }

    /** Fim das boas-vindas: o app para de abrir a tela de boas-vindas depois do login. */
    @PostMapping("/onboarding")
    public ResponseEntity<Void> completeOnboarding(@AuthenticationPrincipal AuthUser user) {
        service.completeOnboarding(user.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/preferences")
    public PreferencesResponse preferences(@AuthenticationPrincipal AuthUser user) {
        return service.preferences(user.id());
    }

    @PutMapping("/preferences")
    public PreferencesResponse updatePreferences(@AuthenticationPrincipal AuthUser user,
                                                 @Valid @RequestBody PreferencesRequest request) {
        return service.updatePreferences(user.id(), request);
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser user) {
        service.delete(user.id());
        return ResponseEntity.noContent().build();
    }

    /** Sair de todos os dispositivos: todo token emitido antes, inclusive o desta requisição, deixa de valer. */
    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal AuthUser user) {
        service.logoutAll(user.id());
        return ResponseEntity.noContent().build();
    }
}
