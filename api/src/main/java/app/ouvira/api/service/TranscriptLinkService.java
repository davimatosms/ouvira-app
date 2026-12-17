package app.ouvira.api.service;

import app.ouvira.api.dto.PublicTranscriptResponse;
import app.ouvira.api.dto.SegmentResponse;
import app.ouvira.api.exception.ShareLinkException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.TranscriptLink;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.TranscriptLinkRepository;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Link público só com a transcrição, para o e-mail a quem participou da reunião (#317). Vale enquanto a
 * reunião existir. O token vai no fragmento da URL ({@code /t/#token}), então não chega a servidores nem logs.
 */
@Service
public class TranscriptLinkService {

    private static final int TOKEN_BYTES = 32;   // 256 bits → 43 caracteres em base64url
    private static final Pattern TOKEN_FORMAT = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final TranscriptLinkRepository links;
    private final MeetingRepository meetings;
    private final SpeakerRepository speakers;
    private final SegmentRepository segments;
    private final String urlPrefix;
    private final SecureRandom random = new SecureRandom();

    public TranscriptLinkService(TranscriptLinkRepository links, MeetingRepository meetings, SpeakerRepository speakers,
                                 SegmentRepository segments, @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.links = links;
        this.meetings = meetings;
        this.speakers = speakers;
        this.segments = segments;
        this.urlPrefix = appUrl.replaceAll("/+$", "") + "/t/#";
    }

    /** URL pública da transcrição; cria o link na primeira vez e devolve o mesmo nas seguintes. */
    @Transactional
    public String urlFor(long meetingId) {
        TranscriptLink link = links.findByMeetingId(meetingId)
                .orElseGet(() -> links.save(new TranscriptLink(meetingId, newToken())));
        return urlPrefix + link.getToken();
    }

    /** Leitura pública pelo token: 404 SHARE_NOT_FOUND se o token não existe ou a reunião não está pronta. */
    @Transactional(readOnly = true)
    public PublicTranscriptResponse open(String token) {
        if (token == null || !TOKEN_FORMAT.matcher(token).matches()) throw ShareLinkException.notFound();
        TranscriptLink link = links.findByToken(token).orElseThrow(ShareLinkException::notFound);
        Meeting m = meetings.findById(link.getMeetingId())
                .filter(x -> Meeting.DONE.equals(x.getStatus()))
                .orElseThrow(ShareLinkException::notFound);

        List<Speaker> speakerList = speakers.findByMeetingIdOrderByIdAsc(m.getId());
        Map<Long, String> labels = new HashMap<>();
        speakerList.forEach(s -> labels.put(s.getId(), s.getLabel()));
        List<SegmentResponse> segmentResponses = segments.findByMeetingIdOrderByStartMsAsc(m.getId()).stream()
                .map((Segment s) -> new SegmentResponse(labels.get(s.getSpeakerId()),
                        s.getStartMs() / 1000, s.getEndMs() / 1000, s.getText()))
                .toList();
        return new PublicTranscriptResponse(m.getTitle(), m.getCreatedAt(), m.getDurationS(),
                SpeakerPalette.toResponses(speakerList), segmentResponses);
    }

    String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
