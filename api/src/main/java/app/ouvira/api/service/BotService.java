package app.ouvira.api.service;

import app.ouvira.api.dto.BotInternalDtos;
import app.ouvira.api.dto.BotSessionResponse;
import app.ouvira.api.dto.BotSettingsRequest;
import app.ouvira.api.dto.BotSettingsResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.AutoJoinRule;
import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.BotSettings;
import app.ouvira.api.model.BotStatus;
import app.ouvira.api.model.CalendarEvent;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingTeam;
import app.ouvira.api.model.TeamMember;
import app.ouvira.api.provider.CalendarProvider;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.BotSettingsRepository;
import app.ouvira.api.repository.CalendarEventRepository;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.MeetingTeamRepository;
import app.ouvira.api.repository.TeamMemberRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Robô de reunião ("Ouvira Notetaker"): agenda as sessões, entrega a próxima ao worker do {@code bot/}, recebe o
 * status e o áudio e cuida do opt-out. A tabela {@code bot_session} é a fila de {@code BOT_JOIN}
 * ({@code FOR UPDATE SKIP LOCKED}); o limite de robôs ao mesmo tempo ({@code ouvira.bot.max-concurrent}) vale na entrega.
 */
@Service
public class BotService {

    private static final Logger log = LoggerFactory.getLogger(BotService.class);

    /** Status que o robô pode informar. */
    static final Set<BotStatus> REPORTABLE = EnumSet.of(BotStatus.ENTRANDO, BotStatus.SALA_DE_ESPERA, BotStatus.GRAVANDO,
            BotStatus.NAO_ADMITIDO, BotStatus.REMOVIDO, BotStatus.ERRO);
    /** Sessões que ainda aceitam o áudio do robô. */
    private static final Set<BotStatus> ACCEPTS_AUDIO = EnumSet.of(BotStatus.ENTRANDO, BotStatus.SALA_DE_ESPERA,
            BotStatus.GRAVANDO, BotStatus.ERRO);
    /** Tirar o robô da chamada vale como pedir para ele sair: nada da reunião é guardado (#349). */
    static final String REMOVED_NOTICE = "O Ouvira foi removido da chamada. Nada desta reunião foi guardado.";
    private static final Set<BotStatus> MIRRORED = EnumSet.of(BotStatus.ENTRANDO, BotStatus.SALA_DE_ESPERA, BotStatus.GRAVANDO,
            BotStatus.NAO_ADMITIDO, BotStatus.REMOVIDO, BotStatus.ERRO, BotStatus.LIMITE, BotStatus.OPT_OUT);

    static final String LIMIT_NOTICE = "Todos os robôs do Ouvira estavam ocupados no horário desta reunião, então ele não entrou. "
            + "Use a extensão do Chrome nesta reunião ou peça o robô de novo mais tarde.";
    static final String MONTH_NOTICE = "Restam menos de 5 minutos no seu limite de %d minutos do mês, então o robô não entrou nesta reunião.";
    static final String DAY_NOTICE = "Restam menos de 5 minutos no seu limite diário de %d minutos para o dia desta reunião, "
            + "então o robô não entrou.";
    static final String RESERVED_NOTICE = "O saldo que resta do seu limite está reservado para outra reunião em que o robô está agora, "
            + "então ele não entrou nesta.";
    static final String FOLLOWER_QUOTA_NOTICE = "Quem pediu o robô para esta reunião está sem minutos disponíveis, então ele não entrou.";
    static final String STOPPED_NOTICE = "O robô parou de gravar depois de %d minutos: %s. A parte gravada foi enviada para transcrição.";
    /** Folga abaixo do limite do pipeline: áudio acima dele é recusado no processamento. */
    static final int PIPELINE_MINUTES = MeetingPipeline.MAX_DURATION_SEC / 60 - 2;
    /** Com menos saldo que isto o robô não entra: avisaria a sala para gravar quase nada. */
    private static final int MIN_MINUTES = 5;
    /** Quanto reservar para uma reunião em andamento sem fim conhecido. */
    private static final int UNKNOWN_END_MINUTES = 60;
    /** O áudio pode sair alguns segundos mais curto que o tempo autorizado e ainda ter parado por ele. */
    private static final int STOP_SLACK_SECONDS = 30;

    /** Qual limite encurtou a gravação; {@code null} quando foi a duração do evento ou a configuração do robô. */
    enum Cap {
        DIA("era o que restava do seu limite diário"),
        MES("era o que restava do seu limite do mês"),
        OUTRA("o restante do seu limite estava reservado para outra reunião em andamento"),
        REUNIAO("uma reunião pode ter no máximo 2 horas");

        private final String reason;

        Cap(String reason) { this.reason = reason; }
    }

    /** Quanto a sessão pode gravar. Com {@code minutes} zero, {@code refusal} diz por que o robô não entra. */
    private record Allowance(int minutes, Cap cap, String refusal) {}
    static final String ZOOM_NOTICE = "O robô do Ouvira ainda não entra em reuniões do Zoom. Use a extensão do Chrome para gravar esta reunião.";

    private final BotSessionRepository sessions;
    private final BotSettingsRepository settings;
    private final CalendarEventRepository events;
    private final MeetingRepository meetings;
    private final MeetingService meetingService;
    private final UploadService uploads;
    private final UsageService usage;
    private final PlanService plans;
    private final JobQueueRepository jobs;
    private final TeamMemberRepository teamMembers;
    private final MeetingTeamRepository meetingTeams;
    private final ObjectMapper json;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final Object claimLock = new Object();

    private final int maxConcurrent;
    private final Duration lead;
    private final Duration horizon;
    private final Duration queueGrace;
    private final Duration stale;
    private final int maxMinutes;
    private final int admitTimeoutMinutes;
    private final int dailyMinutes;
    private final String inviteEmail;

    public BotService(BotSessionRepository sessions, BotSettingsRepository settings, CalendarEventRepository events,
                      MeetingRepository meetings, MeetingService meetingService, UploadService uploads, UsageService usage,
                      PlanService plans, JobQueueRepository jobs,
                      TeamMemberRepository teamMembers, MeetingTeamRepository meetingTeams, ObjectMapper json, Clock clock,
                      PlatformTransactionManager txManager,
                      @Value("${ouvira.bot.max-concurrent:2}") int maxConcurrent,
                      @Value("${ouvira.bot.lead-seconds:60}") long leadSeconds,
                      @Value("${ouvira.bot.schedule-horizon-minutes:15}") long horizonMinutes,
                      @Value("${ouvira.bot.queue-grace-minutes:3}") long graceMinutes,
                      @Value("${ouvira.bot.stale-minutes:5}") long staleMinutes,
                      @Value("${ouvira.bot.max-duration-minutes:240}") int maxMinutes,
                      @Value("${ouvira.bot.admit-timeout-minutes:10}") int admitTimeoutMinutes,
                      @Value("${ouvira.limits.daily-minutes-per-user:120}") int dailyMinutes,
                      @Value("${ouvira.bot.invite-email:}") String inviteEmail) {
        this.sessions = sessions;
        this.settings = settings;
        this.events = events;
        this.meetings = meetings;
        this.meetingService = meetingService;
        this.uploads = uploads;
        this.usage = usage;
        this.plans = plans;
        this.jobs = jobs;
        this.teamMembers = teamMembers;
        this.meetingTeams = meetingTeams;
        this.json = json;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
        this.maxConcurrent = maxConcurrent;
        this.lead = Duration.ofSeconds(leadSeconds);
        this.horizon = Duration.ofMinutes(horizonMinutes);
        this.queueGrace = Duration.ofMinutes(graceMinutes);
        this.stale = Duration.ofMinutes(staleMinutes);
        this.maxMinutes = maxMinutes;
        this.admitTimeoutMinutes = admitTimeoutMinutes;
        this.dailyMinutes = dailyMinutes;
        this.inviteEmail = inviteEmail == null || inviteEmail.isBlank() ? null : inviteEmail.trim();
    }

    // ---- configurações ----

    @Transactional(readOnly = true)
    public BotSettingsResponse settings(long userId) {
        BotSettings s = settings.findById(userId).orElseGet(() -> new BotSettings(userId));
        return new BotSettingsResponse(s.getRule().name(), s.getBotName(), maxConcurrent, inviteEmail);
    }

    @Transactional
    public BotSettingsResponse updateSettings(long userId, BotSettingsRequest request) {
        AutoJoinRule rule = null;
        if (request.rule() != null && !request.rule().isBlank()) {
            try {
                rule = AutoJoinRule.valueOf(request.rule().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("A regra precisa ser TODAS, ORGANIZO, EXTERNOS ou NENHUMA.");
            }
        }
        BotSettings s = settings.findById(userId).orElseGet(() -> new BotSettings(userId));
        s.update(rule, request.botName());
        settings.save(s);
        // a regra mudou: o que já está agendado precisa refletir
        OffsetDateTime now = now();
        for (CalendarEvent ev : events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(userId, now)) reconcile(ev, s.getRule(), now);
        return new BotSettingsResponse(s.getRule().name(), s.getBotName(), maxConcurrent, inviteEmail);
    }

    AutoJoinRule ruleOf(long userId) {
        return settings.findById(userId).map(BotSettings::getRule).orElse(AutoJoinRule.TODAS);
    }

    // ---- agendamento ----

    /** "Enviar robô agora": link colado, sem agenda. */
    @Transactional
    public BotSessionResponse join(long userId, String url) {
        return join(userId, url, null);
    }

    /** participantEmails: opcional, quem a pessoa quer que receba a transcrição se o robô a vir na reunião (#317). */
    @Transactional
    public BotSessionResponse join(long userId, String url, List<String> participantEmails) {
        MeetingLinks.Link link = MeetingLinks.parse(url)
                .orElseThrow(() -> new BadRequestException("Cole um link de reunião do Google Meet ou do Microsoft Teams."));
        if (!link.platform().supported()) throw new BadRequestException(ZOOM_NOTICE);
        OffsetDateTime now = now();
        // se a reunião está na agenda da pessoa, a sessão fica ligada ao evento: título certo e transcrição aos participantes (#317)
        Optional<CalendarEvent> ev = eventFor(userId, link, now);
        String title = ev.map(CalendarEvent::getTitle).filter(t -> t != null && !t.isBlank())
                .orElse("Reunião no " + link.platform().label());
        // o evento só aceita uma sessão não cancelada (uq_bot_session_event): se o robô da agenda já existe
        // (falhou, terminou ou começou há mais de 30 min), esta fica sem evento, como antes, só com o título
        Long eventId = ev.map(CalendarEvent::getId)
                .filter(id -> sessions.findFirstByCalendarEventIdAndStatusNot(id, BotStatus.CANCELADO).isEmpty())
                .orElse(null);
        // o fim do evento vale só para a reserva de saldo: a gravação pedida pelo botão segue até a chamada acabar
        OffsetDateTime end = ev.map(CalendarEvent::getEndsAt).filter(e -> e.isAfter(now)).orElse(null);
        BotSession s = create(userId, eventId, link, title, now, end, true, now);
        if (s.getOwnerId() == userId && s.getCalendarEventId() == null) {
            // sem evento ligado: guarda quem pode receber. Numa nova tentativa, os convidados do evento entram também.
            String fromEvent = eventId == null ? ev.map(CalendarEvent::getAttendeesJson).orElse(null) : null;
            s.setInvitedJson(invited(fromEvent, participantEmails, s.getInvitedJson()));
        }
        return view(s);
    }

    /** Junta convidados (sem repetir e-mail): os que já estavam, os do evento e os digitados. null quando fica vazio. */
    private String invited(String eventAttendeesJson, List<String> typed, String current) {
        java.util.LinkedHashMap<String, CalendarProvider.Attendee> all = new java.util.LinkedHashMap<>();
        for (String raw : new String[] {current, eventAttendeesJson}) {
            if (raw == null || raw.isBlank()) continue;
            try {
                for (CalendarProvider.Attendee a : json.readValue(raw, new com.fasterxml.jackson.core.type.TypeReference<List<CalendarProvider.Attendee>>() {})) {
                    if (a != null && a.email() != null && !a.email().isBlank()) all.putIfAbsent(ParticipantEmailTokens.normalize(a.email()), a);
                }
            } catch (Exception e) {
                log.warn("Convidados ilegíveis ignorados: {}", e.toString());
            }
        }
        if (typed != null) {
            for (String e : typed) {
                if (e == null || e.isBlank()) continue;
                String to = ParticipantEmailTokens.normalize(e);
                all.putIfAbsent(to, new CalendarProvider.Attendee(to, null, false));
            }
        }
        if (all.isEmpty()) return null;
        try {
            return json.writeValueAsString(List.copyOf(all.values()));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Evento da agenda da pessoa com o mesmo link e em andamento ou perto de começar (até 30 min antes, até 15 min depois
     * do fim). Com mais de um, fica o que começa mais perto de agora.
     */
    private Optional<CalendarEvent> eventFor(long userId, MeetingLinks.Link link, OffsetDateTime now) {
        OffsetDateTime latestStart = now.plusMinutes(30);
        return events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(userId, now.minusMinutes(15)).stream()
                .filter(e -> !e.getStartsAt().isAfter(latestStart))
                .filter(e -> MeetingLinks.find(e.getMeetingUrl()).map(l -> l.key().equals(link.key())).orElse(false))
                .min(java.util.Comparator.comparing(e -> Duration.between(e.getStartsAt(), now).abs()));
    }

    /** Roda a cada 30 s: cria as sessões das reuniões que começam em breve e limpa o que ficou para trás. */
    @Transactional
    public int scheduleUpcoming() {
        OffsetDateTime now = now();
        int touched = 0;
        for (CalendarEvent ev : events.findByEndsAtAfterAndStartsAtBefore(now, now.plus(horizon))) {
            reconcile(ev, ruleOf(ev.getOwnerId()), now);
            touched++;
        }
        return touched;
    }

    /** Alinha a sessão de um evento com a regra e a escolha da pessoa (chamado ao sincronizar, ao alternar e no agendador). */
    @Transactional
    public void reconcile(CalendarEvent ev, AutoJoinRule rule, OffsetDateTime now) {
        boolean should = ev.getEndsAt().isAfter(now) && AutoJoinPolicy.shouldJoin(rule, ev.effectiveChoice(), ev);
        Optional<BotSession> existing = sessions.findFirstByCalendarEventIdAndStatusNot(ev.getId(), BotStatus.CANCELADO);
        if (existing.isPresent()) {
            BotSession s = existing.get();
            if (s.getStatus() != BotStatus.AGENDADO || s.isManual()) return;   // "Enviar robô agora" não segue a regra da agenda
            if (!should) {
                cancelSession(s, "O robô não vai entrar nesta reunião.", now);
            } else if (!s.getStartsAt().equals(ev.getStartsAt()) || !s.getEndsAt().equals(ev.getEndsAt())) {
                s.reschedule(ev.getTitle(), ev.getStartsAt(), ev.getEndsAt(), runAt(ev.getStartsAt(), now));
            }
            return;
        }
        if (!should || ev.getStartsAt().isAfter(now.plus(horizon))) return;
        MeetingLinks.Link link = MeetingLinks.find(ev.getMeetingUrl()).orElse(null);
        if (link == null) return;
        create(ev.getOwnerId(), ev.getId(), link, ev.getTitle(), ev.getStartsAt(), ev.getEndsAt(), false, now);
    }

    /** O evento sumiu da agenda: a sessão que ainda não começou deixa de existir. */
    @Transactional
    public void cancelForEvent(Long eventId, String detail) {
        sessions.findFirstByCalendarEventIdAndStatusNot(eventId, BotStatus.CANCELADO)
                .filter(s -> s.getStatus() == BotStatus.AGENDADO)
                .ifPresent(s -> cancelSession(s, detail, now()));
    }

    private BotSession create(long ownerId, Long eventId, MeetingLinks.Link link, String title, OffsetDateTime start,
                              OffsetDateTime end, boolean manual, OffsetDateTime now) {
        // uma sala, um robô: quem chegou primeiro roda o robô; os outros acompanham e recebem o relatório compartilhado
        List<BotSession> hosts = sessions.findHostCandidates(link.key(), BotStatus.OPEN, start.minusMinutes(30), start.plusMinutes(30));
        for (BotSession h : hosts) {
            if (h.getOwnerId() == ownerId) return h;
        }
        BotSession s = new BotSession(ownerId, link.platform(), link.url(), link.key(), title, start, end, runAt(start, now), manual);
        s.setCalendarEventId(eventId);
        if (hosts.isEmpty()) {
            s.moveTo(BotStatus.AGENDADO, null, appendTimeline("[]", BotStatus.AGENDADO, null, now), now);
        } else {
            BotSession host = hosts.get(0);
            s.setHostSessionId(host.getId());
            String note = "Outra pessoa do Ouvira já tem o robô nesta reunião. O relatório vem dela e chega a você pelas equipes que vocês têm em comum.";
            s.moveTo(BotStatus.AGENDADO, note, appendTimeline("[]", BotStatus.AGENDADO, note, now), now);
        }
        return sessions.save(s);
    }

    private OffsetDateTime runAt(OffsetDateTime start, OffsetDateTime now) {
        OffsetDateTime at = start.minus(lead);
        return at.isBefore(now) ? now : at;
    }

    // ---- fila: o worker do bot/ ----

    /** Entrega a próxima sessão ao robô, respeitando o limite de robôs ao mesmo tempo. */
    public Optional<BotInternalDtos.Claim> claim() {
        synchronized (claimLock) {
            return tx.execute(status -> claimLocked());
        }
    }

    private Optional<BotInternalDtos.Claim> claimLocked() {
        OffsetDateTime now = now();
        for (int i = 0; i < 5; i++) {
            Optional<BotSession> next = sessions.lockNextDue(now);
            if (next.isEmpty()) return Optional.empty();
            BotSession s = next.get();
            if (!s.getPlatform().supported()) {
                fail(s, BotStatus.LIMITE, ZOOM_NOTICE, now);
                continue;
            }
            Allowance allowance = allowance(s, now);
            if (allowance.minutes() == 0) {
                failForQuota(s, allowance.refusal(), now);
                continue;
            }
            if (sessions.countByStatusIn(BotStatus.ACTIVE) >= maxConcurrent) {
                if (Duration.between(s.getRunAt(), now).compareTo(queueGrace) > 0) {
                    log.warn("Sessão {} sem vaga de robô; avisando a pessoa", s.getId());
                    fail(s, BotStatus.LIMITE, LIMIT_NOTICE, now);
                    continue;
                }
                return Optional.empty();   // espera uma vaga abrir dentro da tolerância
            }
            s.markClaimed(now);
            s.moveTo(BotStatus.ENTRANDO, null, appendTimeline(s.getStatusTimeline(), BotStatus.ENTRANDO, null, now, allowance), now);
            mirror(s, now);
            String name = settings.findById(s.getOwnerId()).map(BotSettings::getBotName).orElse(BotSettings.DEFAULT_NAME);
            return Optional.of(new BotInternalDtos.Claim(s.getId(), s.getPlatform().name(), s.getMeetingUrl(), name,
                    s.getTitle(), s.getEndsAt(), allowance.minutes(), admitTimeoutMinutes));
        }
        return Optional.empty();
    }

    /**
     * O menor entre a duração do evento, o teto do pipeline e o que resta do mês e do dia em que a reunião começa.
     * Outras reuniões em que o robô está agora pela mesma pessoa têm a duração prevista reservada.
     */
    private Allowance allowance(BotSession s, OffsetDateTime now) {
        int minutes = maxMinutes;
        if (s.getEndsAt() != null && !s.isManual()) {
            long untilEnd = Duration.between(now, s.getEndsAt()).toMinutes() + 30;
            minutes = (int) Math.max(15, Math.min(maxMinutes, untilEnd));
        }
        Cap cap = null;
        if (PIPELINE_MINUTES < minutes) {
            minutes = PIPELINE_MINUTES;
            cap = Cap.REUNIAO;
        }
        long owner = s.getOwnerId();
        int monthlyMinutes = plans.monthlyMinutes(owner);
        long month = monthlyMinutes * 60L - usage.secondsUsedThisMonth(owner);
        long day = dailyMinutes * 60L - usage.secondsEnqueuedOn(owner, s.getStartsAt());
        if (month < MIN_MINUTES * 60) return new Allowance(0, Cap.MES, MONTH_NOTICE.formatted(monthlyMinutes));
        if (day < MIN_MINUTES * 60) return new Allowance(0, Cap.DIA, DAY_NOTICE.formatted(dailyMinutes));
        List<BotSession> others = sessions.findByOwnerIdAndStatusInAndHostSessionIdIsNull(owner, BotStatus.ACTIVE).stream()
                .filter(other -> !other.getId().equals(s.getId()))
                .toList();
        long monthReserved = others.stream().mapToLong(other -> reservedSeconds(other, now)).sum();
        long dayReserved = others.stream()
                .filter(other -> usage.sameDay(other.getStartsAt(), s.getStartsAt()))
                .mapToLong(other -> reservedSeconds(other, now)).sum();
        long monthLeft = month - monthReserved;
        long dayLeft = day - dayReserved;
        long left = Math.min(monthLeft, dayLeft) / 60;
        if (left < MIN_MINUTES) return new Allowance(0, Cap.OUTRA, RESERVED_NOTICE);
        if (left < minutes) {
            minutes = (int) left;
            boolean monthBinds = monthLeft <= dayLeft;
            cap = (monthBinds ? monthReserved : dayReserved) > 0 ? Cap.OUTRA : monthBinds ? Cap.MES : Cap.DIA;
        }
        return new Allowance(minutes, cap, null);
    }

    /**
     * A duração prevista da reunião em andamento, ou o tempo já gravado quando passou dela, nunca além do autorizado.
     * Sem a folga de 30 min: uma pequena sobra não perde nada, porque o áudio do robô não é recusado por cota.
     */
    private long reservedSeconds(BotSession other, OffsetDateTime now) {
        long granted = granted(other).map(Allowance::minutes).orElse(0) * 60L;
        long planned = other.getEndsAt() == null ? UNKNOWN_END_MINUTES * 60L
                : Duration.between(other.getStartsAt(), other.getEndsAt()).toSeconds();
        long elapsed = other.getJoinedAt() == null ? 0 : Duration.between(other.getJoinedAt(), now).toSeconds();
        return Math.min(granted, Math.max(planned, elapsed));
    }

    /** O tempo autorizado quando o robô pegou a sessão, anotado na linha do tempo. */
    private Optional<Allowance> granted(BotSession s) {
        try {
            for (JsonNode n : json.readTree(s.getStatusTimeline() == null ? "[]" : s.getStatusTimeline())) {
                if (n.hasNonNull("maxMinutes")) {
                    Cap cap = n.hasNonNull("cap") ? Cap.valueOf(n.path("cap").asText()) : null;
                    return Optional.of(new Allowance(n.path("maxMinutes").asInt(), cap, null));
                }
            }
        } catch (Exception e) {
            log.warn("Linha do tempo inválida na sessão {} do robô", s.getId());
        }
        return Optional.empty();
    }

    /**
     * Quem pediu o robô está sem saldo: o primeiro acompanhante com saldo assume. Sem nenhum, quem acompanha a sala lê
     * que o limite é de quem pediu o robô, não o seu.
     */
    private void failForQuota(BotSession s, String detail, OffsetDateTime now) {
        List<BotSession> followers = waitingFollowers(s.getId());
        move(s, BotStatus.LIMITE, detail, now);
        Optional<BotSession> heir = followers.stream().filter(f -> allowance(f, now).minutes() > 0).findFirst();
        if (heir.isPresent()) {
            promote(heir.get(), followers);
            move(heir.get(), BotStatus.AGENDADO, null, now);   // some o aviso de que o robô era de outra pessoa
            return;
        }
        for (BotSession f : followers) move(f, BotStatus.LIMITE, FOLLOWER_QUOTA_NOTICE, now);
    }

    /** Quem acompanha a sala e não tirou o robô. */
    private List<BotSession> followersOf(long hostId) {
        return sessions.findByHostSessionId(hostId).stream().filter(f -> f.getStatus() != BotStatus.CANCELADO).toList();
    }

    /** Os que ainda esperam o robô: só eles podem assumir (quem o tirou nunca volta a tê-lo na reunião). */
    private List<BotSession> waitingFollowers(long hostId) {
        return followersOf(hostId).stream().filter(f -> f.getStatus() == BotStatus.AGENDADO).toList();
    }

    /** Um acompanhante passa a ser o dono do robô e os outros passam a acompanhar a sessão dele. */
    private void promote(BotSession heir, List<BotSession> followers) {
        heir.setHostSessionId(null);
        for (BotSession f : followers) {
            if (f != heir) f.setHostSessionId(heir.getId());
        }
    }

    /** O aviso de que a gravação parou no limite, se o áudio chegou a ele. */
    private Optional<String> stoppedByLimit(BotSession s, long meetingId) {
        Optional<Allowance> allowance = granted(s).filter(a -> a.cap() != null);
        if (allowance.isEmpty()) return Optional.empty();
        Integer seconds = jobs.findFirstByMeetingIdOrderByIdDesc(meetingId).map(Job::getAudioSeconds).orElse(null);
        int minutes = allowance.get().minutes();
        if (seconds == null || seconds < minutes * 60 - STOP_SLACK_SECONDS) return Optional.empty();
        return Optional.of(STOPPED_NOTICE.formatted(minutes, allowance.get().cap().reason));
    }

    private void fail(BotSession s, BotStatus status, String detail, OffsetDateTime now) {
        move(s, status, detail, now);
        mirror(s, now);
    }

    /** O robô diz onde está (também serve de sinal de vida). Responde {@code stop} se a pessoa tirou o robô. */
    @Transactional
    public BotInternalDtos.Ack report(long sessionId, String statusName, String detail) {
        BotSession s = find(sessionId);
        BotStatus status = parse(statusName);
        if (!REPORTABLE.contains(status)) throw new BadRequestException("Status inválido para o robô.");
        OffsetDateTime now = now();
        if (!s.getStatus().open()) return new BotInternalDtos.Ack(true);
        if (s.getStatus() == status) {
            s.heartbeat(now);
            return new BotInternalDtos.Ack(false);
        }
        String text = status == BotStatus.REMOVIDO ? REMOVED_NOTICE
                : detail != null && !detail.isBlank() ? detail : defaultDetail(status);
        move(s, status, text, now);
        mirror(s, now);
        return new BotInternalDtos.Ack(!s.getStatus().open());
    }

    private static String defaultDetail(BotStatus status) {
        return switch (status) {
            case NAO_ADMITIDO -> "Ninguém admitiu o Ouvira Notetaker a tempo. Peça ao anfitrião para admitir o robô ou use a extensão nesta reunião.";
            case ERRO -> "O robô não conseguiu entrar nesta reunião.";
            default -> null;
        };
    }

    /** Áudio gravado pelo robô: entra no mesmo caminho do upload e o pipeline normal roda. */
    public BotInternalDtos.AudioReceipt receiveAudio(long sessionId, MultipartFile file) {
        BotSession s = sessions.findById(sessionId).orElseThrow(() -> new NotFoundException("Sessão não encontrada."));
        if (!ACCEPTS_AUDIO.contains(s.getStatus()) || s.getMeetingId() != null) {
            throw new ConflictException("Esta sessão não aceita áudio.");
        }
        String title = s.getTitle() == null || s.getTitle().isBlank() ? "Reunião no " + s.getPlatform().label() : s.getTitle();
        var queued = uploads.uploadFromBot(s.getOwnerId(), file, title, s.getPlatform().meetingSource());
        long meetingId = meetings.findIdByPublicId(queued.id()).orElseThrow();
        return tx.execute(status -> {
            BotSession fresh = sessions.findById(sessionId).orElseThrow();
            OffsetDateTime now = now();
            fresh.setMeetingId(meetingId);
            // depois de um ERRO (gravador falhou, gravação em silêncio), o motivo continua na tela enquanto processa:
            // é ele que explica por que a transcrição pode vir curta ou vazia
            String keep = fresh.getStatus() == BotStatus.ERRO ? fresh.getDetail() : null;
            move(fresh, BotStatus.PROCESSANDO, keep, now);
            mirror(fresh, now);
            // só na sessão de quem pediu o robô: o limite é dela, não de quem acompanha a sala
            if (keep == null) stoppedByLimit(fresh, meetingId).ifPresent(why -> move(fresh, BotStatus.PROCESSANDO, why, now));
            shareWithFollowers(fresh);
            return new BotInternalDtos.AudioReceipt(meetingId);
        });
    }

    /** Quem o robô viu na reunião (#317): guarda os nomes sem repetir, para o e-mail aos participantes. */
    @Transactional
    public void reportParticipants(long sessionId, List<String> names) {
        BotSession s = find(sessionId);
        List<String> clean = names.stream()
                .filter(java.util.Objects::nonNull)
                .map(n -> n.strip().replaceAll("\\s+", " "))
                .filter(n -> !n.isEmpty())
                .distinct()
                .limit(300)
                .toList();
        try {
            s.setParticipantsJson(json.writeValueAsString(clean));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        sessions.save(s);
        log.info("Sessão {}: robô viu {} participante(s)", sessionId, clean.size());
    }

    /**
     * Quem o Meet mostrou falando (#443). Guarda só nome e tempos, em ordem, sem trechos vazios. O nome não vai para o
     * log: ele é dado de quem estava na reunião.
     */
    @Transactional
    public void reportSpeakers(long sessionId, List<app.ouvira.api.dto.BotInternalDtos.SpeakerTurn> turns) {
        BotSession s = find(sessionId);
        List<MeetSpeakers.Turn> clean = turns.stream()
                .filter(t -> t.name() != null && t.endMs() > t.startMs())
                .map(t -> new MeetSpeakers.Turn(t.name().strip().replaceAll("\\s+", " "), t.startMs(), t.endMs()))
                .filter(t -> !t.name().isEmpty())
                .sorted(java.util.Comparator.comparingLong(MeetSpeakers.Turn::startMs))
                .toList();
        try {
            s.setSpeakersJson(json.writeValueAsString(clean));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        sessions.save(s);
        log.info("Sessão {}: robô registrou {} trecho(s) de fala com nome", sessionId, clean.size());
    }

    /** Alguém digitou o comando de saída no chat: apaga tudo desta reunião, como o read.ai. */
    @Transactional
    public void optOut(long sessionId) {
        BotSession s = find(sessionId);
        OffsetDateTime now = now();
        List<BotSession> all = new ArrayList<>(followersOf(s.getId()));
        all.add(s);
        for (BotSession each : all) {
            Long meetingId = each.getMeetingId();
            each.setMeetingId(null);
            move(each, BotStatus.OPT_OUT, "Um participante pediu para o Ouvira sair. Nada desta reunião foi guardado.", now);
            if (meetingId != null && each.getHostSessionId() == null) {
                meetingService.delete(each.getOwnerId(), meetingId);   // áudio, transcrição, resumo, tarefas e trechos
            }
        }
        log.info("Opt-out na sessão {}: reunião apagada", sessionId);
    }

    // ---- ações da pessoa ----

    /** Tira o robô da reunião (antes ou durante). O que foi gravado é descartado. */
    @Transactional
    public BotSessionResponse cancel(long userId, long sessionId) {
        BotSession s = sessions.findByIdAndOwnerId(sessionId, userId).orElseThrow(() -> new NotFoundException("Sessão não encontrada."));
        if (!s.getStatus().open()) throw new ConflictException("Esta sessão já terminou.");
        cancelSession(s, "Você tirou o robô desta reunião.", now());
        if (s.getCalendarEventId() != null) {
            events.findById(s.getCalendarEventId()).ifPresent(e -> e.setAutoJoin(false));   // não volta sozinho
        }
        return view(s);
    }

    private void cancelSession(BotSession s, String detail, OffsetDateTime now) {
        boolean notStarted = s.getStatus() == BotStatus.AGENDADO;
        List<BotSession> followers = notStarted ? waitingFollowers(s.getId()) : followersOf(s.getId());
        move(s, BotStatus.CANCELADO, detail, now);
        if (followers.isEmpty()) return;
        if (notStarted) {
            // o robô ainda não entrou: quem acompanhava assume
            promote(followers.get(0), followers);
        } else {
            for (BotSession f : followers) move(f, BotStatus.CANCELADO, "Quem chamou o robô o tirou da reunião.", now);
        }
    }

    // ---- limpeza ----

    /** Robô que parou de dar sinal de vida e reuniões que ninguém assumiu a tempo. */
    @Transactional
    public int sweep() {
        OffsetDateTime now = now();
        int n = 0;
        for (BotSession s : sessions.findStale(BotStatus.ACTIVE, now.minus(stale))) {
            fail(s, BotStatus.ERRO, "O robô parou de responder durante a reunião.", now);
            n++;
        }
        for (BotSession s : sessions.findByStatusAndCalendarEventIdIsNotNull(BotStatus.AGENDADO)) {
            if (s.getHostSessionId() == null && !s.isManual() && s.getEndsAt() != null && s.getEndsAt().isBefore(now.minusMinutes(5))) {
                fail(s, BotStatus.ERRO, "O robô não estava disponível no horário desta reunião.", now);
                n++;
            }
        }
        return n;
    }

    // ---- leitura ----

    @Transactional(readOnly = true)
    public List<BotSessionResponse> recent(long userId) {
        return sessions.findByOwnerIdOrderByStartsAtDesc(userId, PageRequest.of(0, 30)).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public BotSessionResponse get(long userId, long sessionId) {
        return view(sessions.findByIdAndOwnerId(sessionId, userId).orElseThrow(() -> new NotFoundException("Sessão não encontrada.")));
    }

    /** Sessão ativa ou mais recente de um evento da agenda, se houver. */
    @Transactional(readOnly = true)
    public Optional<BotSessionResponse> forEvent(long eventId) {
        return sessions.findFirstByCalendarEventIdAndStatusNot(eventId, BotStatus.CANCELADO).map(this::view);
    }

    BotSessionResponse view(BotSession s) {
        BotStatus status = s.getStatus();
        String detail = s.getDetail();
        Optional<Meeting> m = s.getMeetingId() == null ? Optional.empty() : meetings.findById(s.getMeetingId());
        if (status == BotStatus.PROCESSANDO && s.getMeetingId() != null) {
            if (m.isPresent() && Meeting.DONE.equals(m.get().getStatus())) {
                status = BotStatus.CONCLUIDO;
            } else if (m.isPresent() && Meeting.FAILED.equals(m.get().getStatus())) {
                status = BotStatus.ERRO;
                detail = "A gravação chegou, mas não deu para processar o áudio. Abra a reunião para tentar de novo.";
            }
        }
        return new BotSessionResponse(s.getPublicId(), s.getPlatform().name(), s.getPlatform().label(), s.getTitle(), s.getStartsAt(),
                status.name(), detail, m.map(Meeting::getPublicId).orElse(null), s.isManual(), s.getHostSessionId() != null,
                s.getJoinedAt(), s.getLeftAt(), timeline(s.getStatusTimeline()));
    }

    // ---- internos ----

    private void shareWithFollowers(BotSession host) {
        List<BotSession> followers = followersOf(host.getId());
        if (followers.isEmpty() || host.getMeetingId() == null) return;
        Set<Long> hostTeams = teamMembers.findByUserId(host.getOwnerId()).stream().map(TeamMember::getTeamId).collect(Collectors.toSet());
        for (BotSession f : followers) {
            f.setMeetingId(host.getMeetingId());
            for (TeamMember tm : teamMembers.findByUserId(f.getOwnerId())) {
                if (hostTeams.contains(tm.getTeamId())
                        && meetingTeams.findByMeetingIdAndTeamId(host.getMeetingId(), tm.getTeamId()).isEmpty()) {
                    meetingTeams.save(new MeetingTeam(host.getMeetingId(), tm.getTeamId(), host.getOwnerId()));
                }
            }
        }
    }

    private void mirror(BotSession host, OffsetDateTime now) {
        if (host.getHostSessionId() != null || !MIRRORED.contains(host.getStatus()) && host.getStatus() != BotStatus.PROCESSANDO) return;
        for (BotSession f : followersOf(host.getId())) {
            move(f, host.getStatus(), host.getDetail(), now);
        }
    }

    private void move(BotSession s, BotStatus status, String detail, OffsetDateTime now) {
        s.moveTo(status, detail, appendTimeline(s.getStatusTimeline(), status, detail, now), now);
    }

    String appendTimeline(String current, BotStatus status, String detail, OffsetDateTime now) {
        return appendTimeline(current, status, detail, now, null);
    }

    private String appendTimeline(String current, BotStatus status, String detail, OffsetDateTime now, Allowance allowance) {
        try {
            JsonNode node = json.readTree(current == null || current.isBlank() ? "[]" : current);
            ArrayNode array = node instanceof ArrayNode a ? a : json.createArrayNode();
            var entry = array.addObject();
            entry.put("status", status.name());
            entry.put("at", now.toString());
            if (detail != null) entry.put("detail", detail);
            if (allowance != null) {
                entry.put("maxMinutes", allowance.minutes());
                if (allowance.cap() != null) entry.put("cap", allowance.cap().name());
            }
            return json.writeValueAsString(array);
        } catch (Exception e) {
            return current;
        }
    }

    List<BotSessionResponse.Entry> timeline(String raw) {
        List<BotSessionResponse.Entry> out = new ArrayList<>();
        try {
            for (JsonNode n : json.readTree(raw == null ? "[]" : raw)) {
                out.add(new BotSessionResponse.Entry(n.path("status").asText(), OffsetDateTime.parse(n.path("at").asText()),
                        n.hasNonNull("detail") ? n.path("detail").asText() : null));
            }
        } catch (Exception e) {
            log.warn("Linha do tempo inválida numa sessão do robô");
        }
        return out;
    }

    private BotSession find(long id) {
        return sessions.findById(id).orElseThrow(() -> new NotFoundException("Sessão não encontrada."));
    }

    private static BotStatus parse(String value) {
        try {
            return BotStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BadRequestException("Status inválido para o robô.");
        }
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
