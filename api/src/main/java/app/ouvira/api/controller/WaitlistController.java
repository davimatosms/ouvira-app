package app.ouvira.api.controller;

import app.ouvira.api.dto.StatusResponse;
import app.ouvira.api.dto.WaitlistConfirmResponse;
import app.ouvira.api.dto.WaitlistRequest;
import app.ouvira.api.service.WaitlistCaptcha;
import app.ouvira.api.service.WaitlistService;
import app.ouvira.api.service.WaitlistService.JoinResult;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/waitlist")
public class WaitlistController {

    private final WaitlistService service;
    private final WaitlistCaptcha captcha;

    public WaitlistController(WaitlistService service, WaitlistCaptcha captcha) {
        this.service = service;
        this.captcha = captcha;
    }

    @PostMapping
    public ResponseEntity<StatusResponse> join(@Valid @RequestBody WaitlistRequest request) {
        captcha.check(request.turnstileToken());
        JoinResult result = service.join(request.email(),
                new WaitlistService.Origin(request.source(), request.utmMedium(), request.utmCampaign(), request.referrer(), request.ref()));
        HttpStatus status = result == JoinResult.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(StatusResponse.ok());
    }

    /**
     * Com {@code Accept: application/json} (a página do front), confirma e responde JSON.
     * Aberto direto no navegador (links de e-mails antigos), redireciona para a página de confirmação,
     * que confirma e mostra o resultado em vez de um JSON cru.
     */
    @GetMapping("/confirm")
    public ResponseEntity<WaitlistConfirmResponse> confirm(@RequestParam("token") String token,
                                                  @RequestHeader(value = HttpHeaders.ACCEPT, required = false) String accept) {
        if (accept != null && accept.contains(MediaType.TEXT_HTML_VALUE)) {
            return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(service.confirmPageUrl(token))).build();
        }
        WaitlistService.ConfirmStatus st = service.confirm(token);
        return ResponseEntity.ok(new WaitlistConfirmResponse("ok", st.refCode(), st.referrals(), st.position()));
    }
}
