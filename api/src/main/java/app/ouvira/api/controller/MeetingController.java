package app.ouvira.api.controller;

import app.ouvira.api.service.PublicIds;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.MeetingDetailResponse;
import app.ouvira.api.dto.MeetingPage;
import app.ouvira.api.dto.MeetingSummaryResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.dto.SummaryRetryResponse;
import app.ouvira.api.dto.TaskRequest;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.dto.UpdateMeetingRequest;
import app.ouvira.api.service.AudioService;
import app.ouvira.api.service.MeetingEventsService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import app.ouvira.api.service.MeetingService;
import app.ouvira.api.service.SummaryRetryService;
import app.ouvira.api.service.TaskService;
import app.ouvira.api.service.UploadService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/meetings")
public class MeetingController {

    private final PublicIds ids;

    private final UploadService uploads;
    private final MeetingService meetings;
    private final TaskService tasks;
    private final MeetingEventsService events;

    private final AudioService audio;
    private final SummaryRetryService summaryRetry;

    public MeetingController(UploadService uploads, MeetingService meetings, TaskService tasks,
                             MeetingEventsService events, AudioService audio, PublicIds ids,
                             SummaryRetryService summaryRetry) {
        this.ids = ids;
        this.summaryRetry = summaryRetry;
        this.audio = audio;
        this.uploads = uploads;
        this.meetings = meetings;
        this.tasks = tasks;
        this.events = events;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<QueueResponse> upload(@AuthenticationPrincipal AuthUser user,
                                                @RequestPart("file") MultipartFile file,
                                                @RequestParam(value = "title", required = false) String title,
                                                @RequestParam(value = "type", required = false) String type,
                                                @RequestParam(value = "source", required = false) String source,
                                                @RequestParam(value = "speakers", required = false) String speakers) {
        String speakersJson = app.ouvira.api.service.MeetSpeakers.fromClient(speakers);   // quem falou, da extensão (#470)
        return ResponseEntity.status(HttpStatus.CREATED).body(uploads.upload(user.id(), file, title, type, source, speakersJson));
    }

    /**
     * Lista paginada (#186): {@code limit} (1 a 100, padrão 50) e {@code before} (id da última reunião da página anterior).
     * Quando há mais, o cabeçalho X-Next-Cursor traz o valor para o próximo {@code before}.
     */
    @GetMapping
    public ResponseEntity<List<MeetingSummaryResponse>> list(@AuthenticationPrincipal AuthUser user,
                                                             @RequestParam(value = "q", required = false) String q,
                                                             @RequestParam(value = "status", required = false) String status,
                                                             @RequestParam(value = "limit", required = false) Integer limit,
                                                             @RequestParam(value = "before", required = false) String before) {
        MeetingPage page = meetings.page(user.id(), q, status, limit, before);
        var response = ResponseEntity.ok();
        if (page.nextCursor() != null) response.header(NEXT_CURSOR, page.nextCursor().toString());
        return response.body(page.items());
    }

    public static final String NEXT_CURSOR = "X-Next-Cursor";

    @GetMapping("/{id}")
    public MeetingDetailResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return meetings.get(user.id(), id);
    }

    @PatchMapping("/{id}")
    public MeetingDetailResponse update(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                        @Valid @RequestBody UpdateMeetingRequest request) {
        long id = ids.meeting(rawId);
        return meetings.update(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        meetings.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    /** Serve o áudio guardado; o Spring responde Range (206) para o player poder avançar e voltar. */
    @GetMapping("/{id}/audio")
    public ResponseEntity<Resource> audio(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        AudioService.AudioFile file = audio.open(user.id(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(new FileSystemResource(file.path()));
    }

    /** Apaga só o áudio; transcrição e resumo continuam. */
    @DeleteMapping("/{id}/audio")
    public ResponseEntity<Void> deleteAudio(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        audio.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/reprocess")
    public ResponseEntity<QueueResponse> reprocess(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(meetings.reprocess(user.id(), id));
    }

    /** Refazer resumo: refaz só o resumo a partir da transcrição salva, em segundo plano (#462). */
    @PostMapping("/{id}/summary/retry")
    public ResponseEntity<SummaryRetryResponse> retrySummary(@AuthenticationPrincipal AuthUser user,
                                                             @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(summaryRetry.start(user.id(), id));
    }

    @GetMapping("/{id}/summary/retry")
    public SummaryRetryResponse summaryRetryStatus(@AuthenticationPrincipal AuthUser user,
                                                   @PathVariable("id") String rawId) {
        return summaryRetry.status(user.id(), ids.meeting(rawId));
    }

    @GetMapping(value = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId) {
        long id = ids.meeting(rawId);
        return events.subscribe(user.id(), id);
    }

    @PostMapping("/{id}/tasks")
    public ResponseEntity<TaskResponse> addTask(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                                @Valid @RequestBody TaskRequest request) {
        long id = ids.meeting(rawId);
        return ResponseEntity.status(HttpStatus.CREATED).body(tasks.create(user.id(), id, request));
    }
}
