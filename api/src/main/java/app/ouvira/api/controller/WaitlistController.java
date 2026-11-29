package app.ouvira.api.controller;

import app.ouvira.api.dto.StatusResponse;
import app.ouvira.api.dto.WaitlistRequest;
import app.ouvira.api.service.WaitlistService;
import app.ouvira.api.service.WaitlistService.JoinResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
        JoinResult result = service.join(request.email(), request.source());
        HttpStatus status = result == JoinResult.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(StatusResponse.ok());
    }

    @GetMapping("/confirm")
    public StatusResponse confirm(@RequestParam("token") String token) {
        service.confirm(token);
        return StatusResponse.ok();
    }
}
