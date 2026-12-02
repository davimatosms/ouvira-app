package app.ouvira.api.service;

import app.ouvira.api.dto.PublicShareResponse;
import app.ouvira.api.dto.SegmentResponse;
import app.ouvira.api.dto.ShareLinkResponse;
import app.ouvira.api.dto.ShareRequest;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.ShareLinkException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.ShareLink;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Summary;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.ShareLinkRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compartilhar (v0.2): o dono cria, consulta e revoga o link; qualquer pessoa com o token lê o resumo.
 * Ver a seção "Compartilhar" de docs/api-contrato.md.
 */
@Service
public class ShareService {

    public static final int MAX_DAYS = 30;
    private static final int TOKEN_BYTES = 32;   // 256 bits → 43 caracteres em base64url
    private static final Pattern TOKEN_FORMAT = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final ShareLinkRepository links;
    private final MeetingRepository meetings;
    private final SpeakerRepository speakers;
    private final SegmentRepository segments;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final Clock clock;
    private final String urlPrefix;
    private final SecureRandom random = new SecureRandom();

    public ShareService(ShareLinkRepository links, MeetingRepository meetings, SpeakerRepository speakers,
                        SegmentRepository segments, SummaryRepository summaries, TaskRepository tasks, Clock clock,
                        @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.links = links;
        this.meetings = meetings;
        this.speakers = speakers;
        this.segments = segments;
        this.summaries = summaries;
        this.tasks = tasks;
        this.clock = clock;
        this.urlPrefix = appUrl.replaceAll("/+$", "") + "/c/#";
    }

    /** Link ativo do dono; sem link ou expirado = 404. */
    @Transactional(readOnly = true)
    public ShareLinkResponse get(long userId, long meetingId) {
        ownedMeeting(userId, meetingId);
        return links.findByMeetingId(meetingId)
                .filter(l -> !l.isExpired(now()))
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Esta reunião não tem link ativo."));
    }

    /** Cria ou substitui (token novo) o link da reunião. */
    @Transactional
    public ShareLinkResponse create(long userId, long meetingId, ShareRequest request) {
        Meeting meeting = ownedMeeting(userId, meetingId);
        if (!Meeting.DONE.equals(meeting.getStatus())) {
            throw new ConflictException("Só dá para compartilhar reuniões prontas.");
        }
        Integer days = request == null ? null : request.expiresInDays();
        if (days != null && (days < 1 || days > MAX_DAYS)) {
            throw new BadRequestException("A validade vai de 1 a 30 dias.");
        }
        boolean include = request != null && Boolean.TRUE.equals(request.includeTranscript());
        OffsetDateTime expiresAt = days == null ? null : now().plus(Duration.ofDays(days));
        links.deleteByMeetingId(meetingId);
        return toResponse(links.save(new ShareLink(meetingId, newToken(), expiresAt, include)));
    }

    /** Revoga o link. Idempotente. */
    @Transactional
    public void revoke(long userId, long meetingId) {
        ownedMeeting(userId, meetingId);
        links.deleteByMeetingId(meetingId);
    }

    /** Leitura pública pelo token: 404 SHARE_NOT_FOUND ou 410 SHARE_EXPIRED. */
    @Transactional(readOnly = true)
    public PublicShareResponse open(String token) {
        if (token == null || !TOKEN_FORMAT.matcher(token).matches()) throw ShareLinkException.notFound();
        ShareLink link = links.findByToken(token).orElseThrow(ShareLinkException::notFound);
        Meeting m = meetings.findById(link.getMeetingId())
                .filter(x -> Meeting.DONE.equals(x.getStatus()))
                .orElseThrow(ShareLinkException::notFound);
        if (link.isExpired(now())) throw ShareLinkException.expired();

        List<Speaker> speakerList = speakers.findByMeetingIdOrderByIdAsc(m.getId());
        List<SegmentResponse> segmentResponses = null;
        if (link.isIncludeTranscript()) {
            Map<Long, String> labels = new HashMap<>();
            speakerList.forEach(s -> labels.put(s.getId(), s.getLabel()));
            segmentResponses = segments.findByMeetingIdOrderByStartMsAsc(m.getId()).stream()
                    .map((Segment s) -> new SegmentResponse(labels.get(s.getSpeakerId()),
                            s.getStartMs() / 1000, s.getEndMs() / 1000, s.getText()))
                    .toList();
        }
        Summary summary = summaries.findById(m.getId()).orElse(null);
        List<PublicShareResponse.PublicTask> taskList = tasks.findByMeetingIdOrderByIdAsc(m.getId()).stream()
                .map(t -> new PublicShareResponse.PublicTask(t.getDescription(), t.getAssignee(), t.getDueDate(),
                        t.isDone(), t.getStartMs() == null ? null : t.getStartMs() / 1000))
                .toList();
        return new PublicShareResponse(m.getTitle(), m.getType(), m.getCreatedAt(), m.getDurationS(),
                SpeakerPalette.toResponses(speakerList),
                summary == null ? null : summary.getSummaryMd(),
                summary == null ? List.of() : List.copyOf(summary.getDecisions()),
                taskList, link.isIncludeTranscript(), segmentResponses, link.getExpiresAt());
    }

    String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private ShareLinkResponse toResponse(ShareLink l) {
        return new ShareLinkResponse(urlPrefix + l.getToken(), l.isIncludeTranscript(), l.getExpiresAt());
    }

    private Meeting ownedMeeting(long userId, long meetingId) {
        return meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
