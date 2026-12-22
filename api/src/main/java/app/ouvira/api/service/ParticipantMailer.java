package app.ouvira.api.service;

import app.ouvira.api.dto.ParticipantEmailResult;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.TooManyRequestsException;
import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.CalendarEvent;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.ParticipantEmailLog;
import app.ouvira.api.provider.CalendarProvider.Attendee;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.CalendarEventRepository;
import app.ouvira.api.repository.ParticipantEmailLogRepository;
import jakarta.annotation.PreDestroy;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Manda a transcrição a quem participou de uma reunião (#317), quando o processamento acaba.
 * Não depende do dono. Só vale quando o robô informou quem viu e há uma lista de quem pode receber: os convidados do
 * evento da agenda ou, no "Enviar robô agora", os e-mails que a pessoa informou.
 * Fica de fora: o dono, quem só foi convidado e não entrou, quem se descadastrou e quem já recebeu.
 * Respeita um limite de e-mails por dia (a cota grátis do SMTP é dividida com os códigos de login).
 * Falha só vira log: nunca derruba o job.
 * Reunião sem robô não tem lista: aí o dono informa os e-mails na tela ({@link #sendManually}).
 */
@Service
public class ParticipantMailer {

    private static final Logger log = LoggerFactory.getLogger(ParticipantMailer.class);
    private static final TypeReference<List<String>> NAMES = new TypeReference<>() {};
    private static final TypeReference<List<Attendee>> ATTENDEES = new TypeReference<>() {};

    /** Por reunião sem robô: o mesmo teto de e-mails que o "Enviar robô agora" aceita. */
    static final int MAX_PER_MEETING = 50;
    /** Envio manual: destinatários por dia por dono, somando as reuniões, para uma conta não gastar o teto de todos. */
    static final int MAX_PER_OWNER_DAY = 50;

    /**
     * Cópia em memória do que cada dono usou hoje: apagar a reunião apaga o registro (cascade), e sem isto
     * apagar e enviar de novo furaria o teto. Vale enquanto a API não reinicia. Só é lido em {@code synchronized}.
     */
    private final Map<Long, DayUse> ownerUse = new HashMap<>();

    private record DayUse(LocalDate day, long count) {}

    /** Total de hoje já visto (banco ou memória): pelo mesmo motivo, apagar reuniões não devolve o teto global. */
    private DayUse totalUse;

    /** Pedidos manuais esperando o SMTP. Cheia, o pedido é recusado antes de gravar qualquer coisa. */
    static final int QUEUE_CAPACITY = 100;

    /** Uma thread só para os e-mails do envio manual, fora do pedido e da trava (como em SummaryRetryService). */
    private final ThreadPoolExecutor outbox;

    private final MeetingAccess access;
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

    @Autowired
    public ParticipantMailer(MeetingAccess access, BotSessionRepository sessions, CalendarEventRepository events, AppUserRepository users,
                             TranscriptLinkService links, EmailSuppressionService suppressions,
                             ParticipantEmailLogRepository sent, EmailSender email, ObjectMapper json, Clock clock,
                             @Value("${ouvira.participant-email.enabled:true}") boolean enabled,
                             @Value("${ouvira.participant-email.daily-cap:200}") int dailyCap,
                             @Value("${ouvira.timezone:America/Sao_Paulo}") String zone) {
        this(access, sessions, events, users, links, suppressions, sent, email, json, clock, enabled, dailyCap, zone,
                new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(QUEUE_CAPACITY),
                        r -> new Thread(r, "enviar-transcricao")));
    }

    ParticipantMailer(MeetingAccess access, BotSessionRepository sessions, CalendarEventRepository events, AppUserRepository users,
                      TranscriptLinkService links, EmailSuppressionService suppressions, ParticipantEmailLogRepository sent,
                      EmailSender email, ObjectMapper json, Clock clock, boolean enabled, int dailyCap, String zone,
                      ThreadPoolExecutor outbox) {
        this.outbox = outbox;
        this.access = access;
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

    /** No desligamento, dá alguns segundos para a fila esvaziar; o que sobrar se perde (o registro já existe). */
    @PreDestroy
    void stop() {
        outbox.shutdown();
        try {
            if (outbox.awaitTermination(8, TimeUnit.SECONDS)) return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        int lost = outbox.shutdownNow().size();
        log.warn("API desligando com envio de transcrição pendente; {} pedido(s) na fila não saíram", lost);
    }

    /** Quantos e-mails saíram. */
    public int meetingReady(long ownerId, long meetingId, String title) {
        if (!enabled) return 0;
        try {
            return send(ownerId, meetingId, title(title));
        } catch (RuntimeException e) {
            log.warn("Transcrição aos participantes da reunião {} falhou: {}", meetingId, e.toString());
            return 0;
        }
    }

    /** A tela só oferece o envio manual quando esta chamada responde verdadeiro. 404 se a reunião não é da pessoa. */
    public boolean canSendManually(long ownerId, long meetingId) {
        return manualBlock(access.owned(ownerId, meetingId)) == null;
    }

    /**
     * Envio pedido pelo dono numa reunião sem robô (#503): áudio importado, gravação no navegador ou extensão.
     * Quem se descadastrou é tratado, em tudo que dá para observar, como quem recebeu (entra na contagem, no
     * registro e nos limites): só o e-mail não sai. Assim o dono não descobre quem se descadastrou.
     * {@code synchronized}: um clique repetido não passa pela deduplicação nem pelo teto ao mesmo tempo
     * (a API roda numa instância só).
     *
     * <p>Aqui só se valida, aplica os tetos e grava. Descadastro e SMTP ficam em {@link #deliver}, depois e fora
     * da trava: nem o tempo nem os números da resposta mudam conforme o endereço. Por isso o registro vale como
     * "pedido aceito": se o SMTP falhar ou a API reiniciar, o e-mail não sai e não há nova tentativa (apagar o
     * registro só de quem falhou voltaria a revelar o descadastro no reenvio).
     */
    public synchronized ParticipantEmailResult sendManually(long ownerId, long meetingId, List<String> emails) {
        Meeting m = access.owned(ownerId, meetingId);
        String block = manualBlock(m);
        if (block != null) throw new ConflictException(block);
        if (outbox.getQueue().remainingCapacity() == 0) {
            throw new TooManyRequestsException("Há muitos envios na fila agora. Tente de novo em alguns minutos.");
        }

        Set<String> recipients = new LinkedHashSet<>();
        emails.forEach(e -> recipients.add(ParticipantEmailTokens.normalize(e)));
        String ownerEmail = ownerEmail(ownerId);
        String title = title(m.getTitle());
        long usedToday = usedToday();
        long usedHere = sent.countByIdMeetingId(meetingId);
        LocalDate today = today();
        long usedByOwner = sent.countManualByOwnerSince(ownerId, startOf(today));
        DayUse remembered = ownerUse.get(ownerId);
        if (remembered != null && remembered.day().equals(today)) usedByOwner = Math.max(usedByOwner, remembered.count());

        List<String> queued = new ArrayList<>();
        String limit = null;
        for (String to : recipients) {
            if (to.equals(ownerEmail)) continue;
            String hash = EmailSuppressionService.hash(to);
            if (sent.existsById(new ParticipantEmailLog.Key(meetingId, hash))) continue;
            // o da reunião não volta amanhã, por isso é avisado com outro texto
            if (usedHere + queued.size() >= MAX_PER_MEETING) {
                limit = "MEETING";
                continue;
            }
            if (usedToday + queued.size() >= dailyCap || usedByOwner + queued.size() >= MAX_PER_OWNER_DAY) {
                limit = "DAY";
                continue;
            }
            sent.save(new ParticipantEmailLog(meetingId, hash));
            noteSent();
            queued.add(to);
        }
        int accepted = queued.size();
        ownerUse.put(ownerId, new DayUse(today, usedByOwner + accepted));
        if (accepted > 0) outbox.execute(() -> deliver(meetingId, title, queued));
        if (accepted > 0) log.info("Reunião {}: envio manual da transcrição aceito para {} endereço(s)", meetingId, accepted);
        return new ParticipantEmailResult(accepted, recipients.size() - accepted, limit);
    }

    private void deliver(long meetingId, String title, List<String> recipients) {
        for (String to : recipients) {
            try {
                if (suppressions.isSuppressed(to)) continue;
                // sem data no texto: a do envio do arquivo pode não ser a da reunião
                email.sendParticipantTranscript(to, title, null, links.urlFor(meetingId), suppressions.unsubscribeUrl(to));
            } catch (RuntimeException e) {
                // só a classe: a mensagem do SMTP costuma trazer o endereço
                log.warn("Transcrição da reunião {} não saiu para um participante: {}", meetingId, e.getClass().getSimpleName());
            }
        }
    }

    /** Por que não dá para enviar à mão, ou null quando dá. */
    private String manualBlock(Meeting m) {
        if (!enabled) return "O envio da transcrição está desligado no momento.";
        if (!Meeting.DONE.equals(m.getStatus())) return "A reunião ainda não está pronta.";
        if (!sessions.findByMeetingId(m.getId()).isEmpty()) {
            return "Nesta reunião o assistente entrou na chamada, e a transcrição vai sozinha a quem participou.";
        }
        return null;
    }

    private static String title(String title) {
        return title == null || title.isBlank() ? "Reunião sem título" : title;
    }

    private String ownerEmail(long ownerId) {
        return users.findById(ownerId).map(u -> ParticipantEmailTokens.normalize(u.getEmail())).orElse("");
    }

    private synchronized long usedToday() {
        LocalDate today = today();
        long used = sent.countBySentAtAfter(startOf(today));
        if (totalUse != null && totalUse.day().equals(today)) used = Math.max(used, totalUse.count());
        totalUse = new DayUse(today, used);
        return used;
    }

    private synchronized void noteSent() {
        LocalDate today = today();
        long used = totalUse != null && totalUse.day().equals(today) ? totalUse.count() : 0;
        totalUse = new DayUse(today, used + 1);
    }

    private LocalDate today() {
        return OffsetDateTime.now(clock).atZoneSameInstant(zone).toLocalDate();
    }

    private OffsetDateTime startOf(LocalDate day) {
        return day.atStartOfDay(zone).toOffsetDateTime();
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
        String ownerEmail = ownerEmail(ownerId);
        Instant at = (ev.isPresent() ? ev.get().getStartsAt() : s.getStartsAt()).toInstant();

        long usedToday = usedToday();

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
            noteSent();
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
