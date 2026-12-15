package app.ouvira.api.controller;

import app.ouvira.api.dto.StatusResponse;
import app.ouvira.api.dto.WaitlistRequest;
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

    public WaitlistController(WaitlistService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<StatusResponse> join(@Valid @RequestBody WaitlistRequest request) {
        JoinResult result = service.join(request.email(),
                new WaitlistService.Origin(request.source(), request.utmMedium(), request.utmCampaign(), request.referrer()));
        HttpStatus status = result == JoinResult.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(StatusResponse.ok());
    }

    /**
     * Com {@code Accept: application/json} (a página do front), confirma e responde JSON.
     * Aberto direto no navegador (links de e-mails antigos), redireciona para a página de confirmação,
     * que confirma e mostra o resultado em vez de um JSON cru.
     */
    @GetMapping("/confirm")
    public ResponseEntity<StatusResponse> confirm(@RequestParam("token") String token,
                                                  @RequestHeader(value = HttpHeaders.ACCEPT, required = false) String accept) {
        if (accept != null && accept.contains(MediaType.TEXT_HTML_VALUE)) {
            return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(service.confirmPageUrl(token))).build();
        }
        service.confirm(token);
        return ResponseEntity.ok(StatusResponse.ok());
    }
}
