package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.AuthResponse;
import app.ouvira.api.dto.EmailStartRequest;
import app.ouvira.api.dto.EmailVerifyRequest;
import app.ouvira.api.dto.GoogleLoginRequest;
import app.ouvira.api.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/google")
    public AuthResponse google(@Valid @RequestBody GoogleLoginRequest request) {
        return service.loginWithGoogle(request.idToken(), request.inviteCode());
    }

    @PostMapping("/email/start")
    public ResponseEntity<Void> start(@Valid @RequestBody EmailStartRequest request) {
        service.startEmail(request.email(), request.turnstileToken(), request.inviteCode());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/email/verify")
    public AuthResponse verify(@Valid @RequestBody EmailVerifyRequest request) {
        return service.verifyEmail(request.email(), request.code(), request.inviteCode());
    }

    /** Token novo com mais 7 dias de validade; exige um token válido (#221). */
    @PostMapping("/refresh")
    public AuthResponse refresh(@AuthenticationPrincipal AuthUser user) {
        return service.refresh(user.id());
    }

    /** O JWT é stateless: sair é o front apagar o token. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }
}
