package app.ouvira.api.service;

import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.CalendarEvent;
import app.ouvira.api.model.ParticipantEmailLog;
import app.ouvira.api.provider.CalendarProvider.Attendee;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.CalendarEventRepository;
import app.ouvira.api.repository.ParticipantEmailLogRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Manda a transcrição a quem participou de uma reunião (#317), quando o processamento acaba.
 * Não depende do dono. Só vale quando o robô informou quem viu e há uma lista de quem pode receber: os convidados do
 * evento da agenda ou, no "Enviar robô agora", os e-mails que a pessoa informou.
 * Fica de fora: o dono, quem só foi convidado e não entrou, quem se descadastrou e quem já recebeu.
 * Respeita um limite de e-mails por dia (a cota grátis do SMTP é dividida com os códigos de login).
 * Falha só vira log: nunca derruba o job.
 */
@Service
public class ParticipantMailer {

    private static final Logger log = LoggerFactory.getLogger(ParticipantMailer.class);
    private static final TypeReference<List<String>> NAMES = new TypeReference<>() {};
    private static final TypeReference<List<Attendee>> ATTENDEES = new TypeReference<>() {};

    private final BotSessionRepository sessions;
    private final CalendarEventRepository events;
    private final AppUserRepository users;
    private final TranscriptLinkService links;
    private final EmailSuppressionService suppressions;
    private final ParticipantEmailLogRepository sent;
    private final EmailSender email;
    private final ObjectMapper json;
    private final Clock clock;
    private final boolean enabled;
    private final int dailyCap;
    private final ZoneId zone;

    public ParticipantMailer(BotSessionRepository sessions, CalendarEventRepository events, AppUserRepository users,
                             TranscriptLinkService links, EmailSuppressionService suppressions,
                             ParticipantEmailLogRepository sent, EmailSender email, ObjectMapper json, Clock clock,
                             @Value("${ouvira.participant-email.enabled:true}") boolean enabled,
                             @Value("${ouvira.participant-email.daily-cap:200}") int dailyCap,
                             @Value("${ouvira.timezone:America/Sao_Paulo}") String zone) {
        this.sessions = sessions;
        this.events = events;
        this.users = users;
        this.links = links;
        this.suppressions = suppressions;
        this.sent = sent;
        this.email = email;
        this.json = json;
        this.clock = clock;
        this.enabled = enabled;
        this.dailyCap = dailyCap;
        this.zone = ZoneId.of(zone);
    }

    /** Quantos e-mails saíram. */
    public int meetingReady(long ownerId, long meetingId, String title) {
        if (!enabled) return 0;
        try {
            return send(ownerId, meetingId, title == null || title.isBlank() ? "Reunião sem título" : title);
        } catch (RuntimeException e) {
            log.warn("Transcrição aos participantes da reunião {} falhou: {}", meetingId, e.toString());
            return 0;
        }
    }

    private int send(long ownerId, long meetingId, String title) {
        // a reunião precisa da lista de quem o robô viu e de quem pode receber: os convidados do evento da agenda
        // ou, no "Enviar robô agora" sem evento, os e-mails que a pessoa informou
        Optional<BotSession> session = sessions.findByMeetingId(meetingId).stream()
                .filter(s -> s.getParticipantsJson() != null && (s.getCalendarEventId() != null || s.getInvitedJson() != null))
                .findFirst();
        if (session.isEmpty()) return 0;
        BotSession s = session.get();
        Optional<CalendarEvent> ev = s.getCalendarEventId() == null ? Optional.empty() : events.findById(s.getCalendarEventId());
        if (ev.isEmpty() && s.getInvitedJson() == null) return 0;

        List<String> seen = read(s.getParticipantsJson(), NAMES);
        List<Attendee> invited = ev.isPresent() ? read(ev.get().getAttendeesJson(), ATTENDEES) : read(s.getInvitedJson(), ATTENDEES);
        String ownerEmail = users.findById(ownerId).map(u -> ParticipantEmailTokens.normalize(u.getEmail())).orElse("");
        Instant at = (ev.isPresent() ? ev.get().getStartsAt() : s.getStartsAt()).toInstant();

        OffsetDateTime startOfDay = OffsetDateTime.now(clock).atZoneSameInstant(zone).toLocalDate()
                .atStartOfDay(zone).toOffsetDateTime();
        long usedToday = sent.countBySentAtAfter(startOfDay);

        int count = 0;
        for (Attendee a : ParticipantMatcher.match(seen, invited)) {
            String to = ParticipantEmailTokens.normalize(a.email());
            if (a.self() || to.equals(ownerEmail) || suppressions.isSuppressed(to)) continue;
            String hash = EmailSuppressionService.hash(to);
            if (sent.existsById(new ParticipantEmailLog.Key(meetingId, hash))) continue;
            if (usedToday + count >= dailyCap) {
                log.warn("Limite diário de {} transcrições a participantes atingido; reunião {} parou no meio", dailyCap, meetingId);
                break;
            }
            email.sendParticipantTranscript(to, title, at, links.urlFor(meetingId), suppressions.unsubscribeUrl(to));
            sent.save(new ParticipantEmailLog(meetingId, hash));
            count++;
        }
        if (count > 0) log.info("Reunião {}: transcrição enviada a {} participante(s)", meetingId, count);
        return count;
    }

    private <T> List<T> read(String raw, TypeReference<List<T>> type) {
        try {
            List<T> list = json.readValue(raw, type);
            return list == null ? List.of() : list;
        } catch (Exception e) {
            return List.of();
        }
    }
}
