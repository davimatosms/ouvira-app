package app.ouvira.api.controller;

import app.ouvira.api.service.PublicIds;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.LiveMeetingResponse;
import app.ouvira.api.dto.LiveStartRequest;
import app.ouvira.api.dto.LiveViewResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.service.LiveMeetingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Reunião ao vivo: começar, receber os trechos de áudio, ver o estado e parar. */
@RestController
@RequestMapping("/api/meetings")
public class LiveMeetingController {

    private final PublicIds ids;

    private final LiveMeetingService live;

    public LiveMeetingController(LiveMeetingService live, PublicIds ids) {
        this.ids = ids;
        this.live = live;
    }

    @PostMapping("/live")
    public ResponseEntity<LiveMeetingResponse> start(@AuthenticationPrincipal AuthUser user,
                                                     @Valid @RequestBody(required = false) LiveStartRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(live.start(user.id(), body == null ? null : body.title(), body == null ? null : body.type()));
    }

    @PostMapping(value = "/{id}/live/chunks", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<LiveMeetingResponse> chunk(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                                     @RequestPart("file") MultipartFile file,
                                                     @RequestParam("seq") int seq,
                                                     @RequestParam(value = "startMs", defaultValue = "0") long startMs) {
        long id = ids.meeting(rawId);
        return ResponseEntity.accepted().body(live.chunk(user.id(), id, file, seq, startMs));
    }

    @PostMapping("/{id}/live/stop")
    public ResponseEntity<QueueResponse> stop(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                              @RequestBody(required = false) String body) {
        long id = ids.meeting(rawId);
        String speakersJson = app.ouvira.api.service.MeetSpeakers.fromClient(body);   // quem falou, da extensão (#470)
        return ResponseEntity.status(HttpStatus.CREATED).body(live.stop(user.id(), id, speakersJson));
    }

    /** Sinal de vida durante a pausa: a reunião não é fechada como abandonada (#180). */
    @PostMapping("/{id}/live/ping")
    public LiveMeetingResponse ping(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        return live.ping(user.id(), ids.meeting(rawId));
    }

    /** Descarta a reunião ao vivo parcial quando a extensão enviou a gravação inteira de outro jeito (#180). */
    @DeleteMapping("/{id}/live")
    public ResponseEntity<Void> discard(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        live.discard(user.id(), ids.meeting(rawId));
        return ResponseEntity.noContent().build();
    }

    /** Para a tela abrir (ou reabrir) no meio da reunião: trechos já transcritos e as notas até agora. */
    @GetMapping("/{id}/live")
    public LiveViewResponse view(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return live.view(user.id(), id);
    }
}
