package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.ParticipantEmailAvailability;
import app.ouvira.api.dto.ParticipantEmailRequest;
import app.ouvira.api.dto.ParticipantEmailResult;
import app.ouvira.api.service.ParticipantMailer;
import app.ouvira.api.service.PublicIds;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Transcrição por e-mail a participantes de reunião sem robô (#503). Só o dono. */
@RestController
public class ParticipantEmailController {

    private final ParticipantMailer mailer;
    private final PublicIds ids;

    public ParticipantEmailController(ParticipantMailer mailer, PublicIds ids) {
        this.mailer = mailer;
        this.ids = ids;
    }

    @GetMapping("/api/meetings/{id}/participant-email")
    public ParticipantEmailAvailability get(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        return new ParticipantEmailAvailability(mailer.canSendManually(user.id(), ids.meeting(rawId)));
    }

    /** Caminho próprio para o limite de frequência (WebConfig) não contar a leitura acima. */
    @PostMapping("/api/meetings/{id}/participant-email/send")
    public ParticipantEmailResult send(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                       @Valid @RequestBody ParticipantEmailRequest request) {
        return mailer.sendManually(user.id(), ids.meeting(rawId), request.emails());
    }
}
