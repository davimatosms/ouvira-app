package app.ouvira.api.controller;

import app.ouvira.api.dto.PublicTranscriptResponse;
import app.ouvira.api.service.TranscriptLinkService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Leitura pública da transcrição enviada a quem participou (#317). Sem autenticação; cache e noindex vêm do PublicRouteHeadersFilter. */
@RestController
public class TranscriptLinkController {

    private final TranscriptLinkService transcripts;

    public TranscriptLinkController(TranscriptLinkService transcripts) {
        this.transcripts = transcripts;
    }

    @GetMapping("/api/public/transcricao/{token}")
    public PublicTranscriptResponse open(@PathVariable String token) {
        return transcripts.open(token);
    }
}
